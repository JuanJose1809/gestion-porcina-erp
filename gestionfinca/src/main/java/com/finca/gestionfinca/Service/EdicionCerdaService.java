package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.EdicionCerdaDTO;
import com.finca.gestionfinca.Dto.EditarCerdaRequestDTO;
import com.finca.gestionfinca.Dto.EditarDesteteRequestDTO;
import com.finca.gestionfinca.Dto.EditarInseminacionRequestDTO;
import com.finca.gestionfinca.Dto.EditarPartoRequestDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Correcciones a mano: datos, estado, inseminaciones y partos de una cerda.
 *
 * El flujo normal (CerdaService, InseminacionService, PartoService) avanza paso a paso y rechaza saltos.
 * Aquí sí se puede saltar a cualquier estado, porque sirve para arreglar errores y cargar historial viejo.
 * Lo único que se exige es que el resultado tenga sentido (ver problemaDeCoherencia).
 */
@Service
@RequiredArgsConstructor
public class EdicionCerdaService {

    /** Dos servicios con menos días que estos son el mismo celo (ej. mañana y tarde), no una repetición. */
    private static final int DIAS_MISMO_CELO = 5;
    private static final int PERDIDAS_BAJA_CALIDAD = 3;
    /** Así empieza el motivo que pone el sistema; sirve para no tocar un motivo escrito a mano. */
    private static final String MOTIVO_AUTOMATICO = "Parto con ";

    private final CerdaService cerdaService;
    private final PartoService partoService;
    private final CerdaRepository cerdaRepository;
    private final InseminacionRepository inseminacionRepository;
    private final PartoRepository partoRepository;
    private final LechonRepository lechonRepository;
    private final LoteLechonesRepository loteRepository;
    private final DesteteRepository desteteRepository;
    private final DesteteService desteteService;

    @Transactional(readOnly = true)
    public EdicionCerdaDTO obtener(String serial) {
        return mapear(cerdaService.buscarActiva(serial));
    }

    // ==========================================
    // DATOS Y ESTADO
    // ==========================================

    @Transactional
    public EdicionCerdaDTO editarDatos(String serial, EditarCerdaRequestDTO req) {
        Cerda cerda = cerdaService.buscarActiva(serial);

        String nuevoSerial = req.serial().trim().toUpperCase();
        if (!nuevoSerial.equals(cerda.getSerial())) {
            if (cerdaRepository.existsBySerial(nuevoSerial)) {
                throw new IllegalArgumentException("Ya existe otra cerda con el serial " + nuevoSerial
                        + ". Revisa también la papelera.");
            }
            cerda.setSerial(nuevoSerial);
        }

        cerda.setUbicacion(cerdaService.validarNuevaUbicacion(req.ubicacion(), cerda.getUbicacion()));
        cerda.setPartosPrevios(req.partosPrevios() != null ? req.partosPrevios() : 0);

        Banda banda = cerdaService.bandaParaEstado(req.bandaId(), req.estado());
        boolean cambiaBanda = !Objects.equals(idDe(banda), idDe(cerda.getBanda()));
        if (cambiaBanda && cerda.getEstado() == EstadoCerda.LACTANCIA && req.estado() == EstadoCerda.LACTANCIA) {
            throw new IllegalArgumentException("La cerda ya parió: no puede cambiar de banda hasta que se destete.");
        }
        cerda.setBanda(banda);

        boolean esBajaCalidad = "BAJA_CALIDAD".equals(req.calidad());
        cerda.setCalidad(esBajaCalidad ? "BAJA_CALIDAD" : "BUENA");
        cerda.setMotivoBajaCalidad(esBajaCalidad ? textoONull(req.motivoBajaCalidad()) : null);

        aplicarEstado(cerda, req);
        return mapear(cerdaRepository.save(cerda));
    }

    private void aplicarEstado(Cerda cerda, EditarCerdaRequestDTO req) {
        boolean cambioEstado = cerda.getEstado() != req.estado();
        cerda.setEstado(req.estado());

        if (cambioEstado) {
            String problema = problemaDeCoherencia(cerda, false);
            if (problema != null) throw new IllegalArgumentException(problema);
        }

        switch (req.estado()) {
            case VACIA -> cerdaService.dejarVacia(cerda, cerda.getBanda());
            case CON_PRODUCTO -> {
                cerdaService.validarFechasProducto(req.fechaInicioProducto(), req.fechaFinProducto());
                cerda.setFechaInicioProducto(req.fechaInicioProducto());
                cerda.setFechaFinProducto(req.fechaFinProducto());
                cerda.setFechaInicioCalor(null);
            }
            case EN_CALOR -> {
                exigirFechaPasada(req.fechaInicioCalor(), "entrada en calor");
                cerda.setFechaInicioCalor(req.fechaInicioCalor());
            }
            case INSEMINADA -> {
                if (cambioEstado) marcarRecelos(ultimaInseminacion(cerda), 0);
            }
            case GESTACION -> {
                Inseminacion ultima = ultimaInseminacion(cerda);
                int recelos = req.recelosValidados() != null ? req.recelosValidados() : 1;
                if (recelos < 1 || recelos > 2) {
                    throw new IllegalArgumentException("Los recelos validados deben ser 1 o 2.");
                }
                if (ultima != null && (cambioEstado || !Integer.valueOf(recelos).equals(ultima.getRecelosValidados()))) {
                    marcarRecelos(ultima, recelos);
                }
            }
            case LACTANCIA -> { /* el parto manda; se corrige en su pestaña */ }
            default -> {
                if (cambioEstado) throw new IllegalArgumentException("Estado no soportado: " + req.estado());
            }
        }

        // Si dejó de estar preñada sin parir, esa inseminación falló. Si no se marca,
        // el calendario seguiría anunciando vacunas y un parto que no va a ocurrir.
        boolean sinPrenez = req.estado() == EstadoCerda.VACIA || req.estado() == EstadoCerda.CON_PRODUCTO
                || req.estado() == EstadoCerda.EN_CALOR;
        if (cambioEstado && sinPrenez) {
            marcarFallidasSinParto(cerda, LocalDate.MAX);
        }
    }

    // ==========================================
    // INSEMINACIONES
    // ==========================================

    @Transactional
    public EdicionCerdaDTO agregarInseminacion(String serial, EditarInseminacionRequestDTO req) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        String problemaPrevio = problemaDeCoherencia(cerda, true);

        if (req.dejarComoActual()) {
            exigirBanda(cerda);
            Inseminacion ultima = ultimaInseminacion(cerda);
            Parto ultimoParto = ultimoParto(cerda);
            if ((ultima != null && ultima.getFechaInseminacion().isAfter(req.fechaInseminacion()))
                    || (ultimoParto != null && !ultimoParto.getFechaPartoReal().isBefore(req.fechaInseminacion()))) {
                throw new IllegalArgumentException("Esta inseminación no puede ser la actual: la cerda tiene otra "
                        + "inseminación o un parto más reciente. Desmarca la casilla para guardarla solo en el historial.");
            }
            marcarFallidasSinParto(cerda, req.fechaInseminacion().minusDays(DIAS_MISMO_CELO));
            cerda.setEstado(EstadoCerda.INSEMINADA);
            cerdaRepository.save(cerda);
        }

        Inseminacion nueva = new Inseminacion();
        nueva.setCerda(cerda);
        nueva.setRecelosValidados(0);
        copiar(req, nueva);
        if (req.dejarComoActual()) nueva.setExitoso(null);
        inseminacionRepository.save(nueva);

        return terminar(cerda, problemaPrevio);
    }

    @Transactional
    public EdicionCerdaDTO editarInseminacion(String serial, Long id, EditarInseminacionRequestDTO req) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        String problemaPrevio = problemaDeCoherencia(cerda, true);
        Inseminacion inseminacion = buscarInseminacion(cerda, id);
        copiar(req, inseminacion);
        inseminacionRepository.save(inseminacion);
        return terminar(cerda, problemaPrevio);
    }

    @Transactional
    public EdicionCerdaDTO eliminarInseminacion(String serial, Long id) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        String problemaPrevio = problemaDeCoherencia(cerda, true);
        inseminacionRepository.delete(buscarInseminacion(cerda, id));

        // Si era la inseminación que la tenía preñada, ya no puede seguir en ese estado.
        if (problemaPrevio == null && problemaDeCoherencia(cerda, true) != null) {
            cerda.setEstado(EstadoCerda.VACIA);
            cerdaRepository.save(cerda);
        }
        return terminar(cerda, problemaPrevio);
    }

    private void copiar(EditarInseminacionRequestDTO req, Inseminacion destino) {
        destino.setFechaInseminacion(req.fechaInseminacion());
        destino.setHorario(req.horario().trim().toUpperCase());
        destino.setEncargado(req.encargado().trim());
        destino.setTipoSemen(req.tipoSemen().trim());
        destino.setCostoInseminacion(req.costoInseminacion());
        destino.setObservaciones(textoONull(req.observaciones()));
        destino.setExitoso(req.exitoso());
    }

    // ==========================================
    // PARTOS
    // ==========================================

    @Transactional
    public EdicionCerdaDTO agregarParto(String serial, EditarPartoRequestDTO req) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        String problemaPrevio = problemaDeCoherencia(cerda, true);
        validarParto(cerda, null, req);

        if (req.dejarComoActual()) {
            exigirBanda(cerda);
            Inseminacion ultima = ultimaInseminacion(cerda);
            Parto ultimoParto = ultimoParto(cerda);
            if ((ultima != null && ultima.getFechaInseminacion().isAfter(req.fechaPartoReal()))
                    || (ultimoParto != null && ultimoParto.getFechaPartoReal().isAfter(req.fechaPartoReal()))) {
                throw new IllegalArgumentException("Este parto no puede ser el actual: la cerda tiene una inseminación "
                        + "o un parto más reciente. Desmarca la casilla para guardarlo solo en el historial.");
            }
            if (ultima != null && ultima.getExitoso() == null) {
                ultima.setExitoso(true);
                inseminacionRepository.save(ultima);
            }
            cerda.setEstado(EstadoCerda.LACTANCIA);
            cerdaRepository.save(cerda);
        }

        Parto parto = new Parto();
        parto.setCerda(cerda);
        parto.setBanda(cerda.getBanda());
        copiar(req, parto);
        partoRepository.save(parto);

        // Un parto antiguo es solo historial: sus lechones ya no están, no deben inflar el lote.
        if (req.dejarComoActual()) {
            LoteLechones lote = partoService.sumarAlLoteDeLaBanda(parto.getBanda(), parto.getNacidosVivos(), parto.getFechaPartoReal());
            crearLechones(parto, lote, parto.getNacidosVivos());
        }

        if (perdidas(parto) >= PERDIDAS_BAJA_CALIDAD) reevaluarCalidad(cerda);
        return terminar(cerda, problemaPrevio);
    }

    @Transactional
    public EdicionCerdaDTO editarParto(String serial, Long id, EditarPartoRequestDTO req) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        String problemaPrevio = problemaDeCoherencia(cerda, true);
        Parto parto = buscarParto(cerda, id);
        validarParto(cerda, id, req);

        int perdidasAntes = perdidas(parto);
        int diferenciaVivos = req.nacidosVivos() - parto.getNacidosVivos();
        boolean esCamadaActual = cerda.getEstado() == EstadoCerda.LACTANCIA
                && parto.getId().equals(ultimoParto(cerda).getId());

        copiar(req, parto);
        partoRepository.save(parto);
        completarPesoAlNacer(parto);
        ajustarLechones(parto, diferenciaVivos, esCamadaActual);
        desteteService.recalcularPorParto(parto);

        if (perdidasAntes != perdidas(parto)) reevaluarCalidad(cerda);
        return terminar(cerda, problemaPrevio);
    }

    @Transactional
    public EdicionCerdaDTO eliminarParto(String serial, Long id) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        String problemaPrevio = problemaDeCoherencia(cerda, true);
        Parto parto = buscarParto(cerda, id);

        if (!desteteRepository.findByPartoId(id).isEmpty()) {
            throw new IllegalArgumentException("Este parto ya tiene un destete. Borra primero el destete en su pestaña.");
        }
        // Los cerdos de otras madres que ella estaba criando vuelven a figurar con la que los parió.
        for (Lechon adoptado : lechonRepository.findByCerdaActualId(cerda.getId())) {
            boolean esAjeno = adoptado.getParto() != null && !adoptado.getParto().getCerda().getId().equals(cerda.getId());
            if (esAjeno && adoptado.getPesoDestete() == null) {
                adoptado.setCerdaActual(adoptado.getParto().getCerda());
                lechonRepository.save(adoptado);
            }
        }

        List<Lechon> lechones = lechonRepository.findByPartoId(id);
        LoteLechones lote = lechones.isEmpty() ? null : lechones.get(0).getLote();
        if (lote != null) {
            int vivos = (int) lechones.stream().filter(this::estaVivo).count();
            lechonRepository.deleteAll(lechones);
            partoService.cambiarCantidadLote(lote, -vivos);

            // Si el lote existía solo por este parto y no tiene costos, se borra para no dejarlo vacío.
            boolean sinCostos = lote.getCostoTotalLote() == null || lote.getCostoTotalLote().signum() == 0;
            if (sinCostos && lote.getCantidadCerdosActual() == 0 && lechonRepository.findByLoteId(lote.getId()).isEmpty()) {
                loteRepository.delete(lote);
                lote = null;
            }
        }
        partoRepository.delete(parto);

        // Si era el parto actual, la cerda vuelve a como estaba antes de parir.
        if (problemaPrevio == null && problemaDeCoherencia(cerda, true) != null) {
            cerda.setEstado(EstadoCerda.GESTACION);
            if (problemaDeCoherencia(cerda, true) != null) {
                cerda.setEstado(EstadoCerda.VACIA); // no tiene una inseminación de la cual estar preñada
            } else if (lote != null) {
                lote.setEstado("ABIERTO"); // falta su parto otra vez: que entre a este mismo lote
                loteRepository.save(lote);
            }
            cerdaRepository.save(cerda);
        }

        if (perdidas(parto) >= PERDIDAS_BAJA_CALIDAD) reevaluarCalidad(cerda);
        return terminar(cerda, problemaPrevio);
    }

    private void validarParto(Cerda cerda, Long idPropio, EditarPartoRequestDTO req) {
        if (req.nacidosVivos() + req.nacidosMuertos() + req.sacrificados() + req.momias() == 0) {
            throw new IllegalArgumentException("El parto debe tener al menos una cría.");
        }
        boolean repetido = partos(cerda).stream()
                .anyMatch(p -> !p.getId().equals(idPropio) && p.getFechaPartoReal().equals(req.fechaPartoReal()));
        if (repetido) {
            throw new IllegalArgumentException("Esta cerda ya tiene un parto registrado el " + req.fechaPartoReal() + ".");
        }
    }

    private void copiar(EditarPartoRequestDTO req, Parto destino) {
        destino.setFechaPartoReal(req.fechaPartoReal());
        destino.setNacidosVivos(req.nacidosVivos());
        destino.setNacidosMuertos(req.nacidosMuertos());
        destino.setSacrificados(req.sacrificados());
        destino.setMomias(req.momias());
        destino.setPesoPromedioNacimiento(
                req.pesoPromedioNacimiento() != null ? req.pesoPromedioNacimiento() : BigDecimal.ZERO);
        destino.setObservaciones(textoONull(req.observaciones()));
    }

    /** Si cambió la cantidad de nacidos vivos, el lote y sus lechones deben cambiar igual. */
    private void ajustarLechones(Parto parto, int diferencia, boolean esCamadaActual) {
        if (diferencia == 0) return;

        List<Lechon> lechones = lechonRepository.findByPartoId(parto.getId());
        if (lechones.isEmpty()) {
            // Sin lechones guardados: o es un parto antiguo (no se toca el lote) o nacieron 0 vivos.
            if (esCamadaActual && diferencia > 0) {
                LoteLechones lote = partoService.sumarAlLoteDeLaBanda(parto.getBanda(), diferencia, parto.getFechaPartoReal());
                crearLechones(parto, lote, diferencia);
            }
            return;
        }

        LoteLechones lote = lechones.get(0).getLote();
        if (diferencia > 0) {
            crearLechones(parto, lote, diferencia);
        } else {
            List<Lechon> vivos = lechones.stream().filter(l -> estaVivo(l) && l.getPesoDestete() == null).toList();
            int sobran = -diferencia;
            if (sobran > vivos.size()) {
                throw new IllegalArgumentException("No se pueden quitar " + sobran + " lechones: de esa camada solo quedan "
                        + vivos.size() + " vivos sin destetar en " + lote.getSerialLote() + ".");
            }
            lechonRepository.deleteAll(new ArrayList<>(vivos.subList(vivos.size() - sobran, vivos.size())));
        }
        partoService.cambiarCantidadLote(lote, diferencia);
    }

    /** A los que no se pesaron al nacer se les pone el promedio del parto, para poder calcular la ganancia. */
    private void completarPesoAlNacer(Parto parto) {
        if (parto.getPesoPromedioNacimiento().signum() <= 0) return;
        for (Lechon lechon : lechonRepository.findByPartoId(parto.getId())) {
            if (lechon.getPesoNacimiento() == null) {
                lechon.setPesoNacimiento(parto.getPesoPromedioNacimiento());
                lechonRepository.save(lechon);
            }
        }
    }

    private void crearLechones(Parto parto, LoteLechones lote, int cantidad) {
        List<Lechon> nuevos = new ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            Lechon lechon = new Lechon();
            lechon.setLote(lote);
            lechon.setParto(parto);
            lechon.setGenero("SIN_DATO"); // en la edición se escriben cantidades, no cría por cría
            lechon.setPesoActual(parto.getPesoPromedioNacimiento());
            lechon.setPesoNacimiento(parto.getPesoPromedioNacimiento().signum() > 0 ? parto.getPesoPromedioNacimiento() : null);
            lechon.setCerdaActual(parto.getCerda());
            lechon.setEstado("VIVO");
            nuevos.add(lechon);
        }
        lechonRepository.saveAll(nuevos);
    }

    /** Vuelve a aplicar la regla "3 o más pérdidas = baja calidad" sin tocar un motivo escrito a mano. */
    private void reevaluarCalidad(Cerda cerda) {
        String motivo = cerda.getMotivoBajaCalidad();
        boolean puestaAMano = "BAJA_CALIDAD".equals(cerda.getCalidad())
                && (motivo == null || !motivo.startsWith(MOTIVO_AUTOMATICO));
        if (puestaAMano) return;

        Parto malo = partos(cerda).stream()
                .filter(p -> perdidas(p) >= PERDIDAS_BAJA_CALIDAD).findFirst().orElse(null);
        cerda.setCalidad(malo != null ? "BAJA_CALIDAD" : "BUENA");
        cerda.setMotivoBajaCalidad(malo != null
                ? MOTIVO_AUTOMATICO + perdidas(malo) + " pérdidas" : null);
        cerdaRepository.save(cerda);
    }

    // ==========================================
    // DESTETES
    // ==========================================

    @Transactional
    public EdicionCerdaDTO editarDestete(String serial, Long id, EditarDesteteRequestDTO req) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        desteteService.editar(cerda, id, req);
        return mapear(cerda);
    }

    @Transactional
    public EdicionCerdaDTO eliminarDestete(String serial, Long id) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        desteteService.eliminar(cerda, id);
        return mapear(cerda);
    }

    // ==========================================
    // COHERENCIA ENTRE ESTADO E HISTORIAL
    // ==========================================

    /**
     * Devuelve null si el estado concuerda con el historial, o el mensaje de lo que está mal.
     * revisarResultado=false al cambiar el estado: ahí el resultado de la inseminación se corrige solo.
     */
    private String problemaDeCoherencia(Cerda cerda, boolean revisarResultado) {
        Inseminacion ultima = ultimaInseminacion(cerda);
        Parto parto = ultimoParto(cerda);

        if (cerda.getEstado() == EstadoCerda.INSEMINADA || cerda.getEstado() == EstadoCerda.GESTACION) {
            if (ultima == null || (parto != null && !parto.getFechaPartoReal().isBefore(ultima.getFechaInseminacion()))) {
                return "Una cerda en " + cerda.getEstado() + " necesita una inseminación posterior a su último parto. "
                        + "Agrégala en la pestaña Inseminaciones o cambia el estado.";
            }
            if (revisarResultado && Boolean.FALSE.equals(ultima.getExitoso())) {
                return "La inseminación actual no puede quedar como \"No quedó preñada\" mientras la cerda está en "
                        + cerda.getEstado() + ". Cambia primero el estado de la cerda.";
            }
        }
        if (cerda.getEstado() == EstadoCerda.LACTANCIA
                && (parto == null || (ultima != null && ultima.getFechaInseminacion().isAfter(parto.getFechaPartoReal())))) {
            return "Una cerda en LACTANCIA necesita un parto posterior a su última inseminación. "
                    + "Agrégalo en la pestaña Partos o cambia el estado.";
        }
        return null;
    }

    /** Cierra cada cambio del historial. Si algo no cuadra lanza error y la transacción deshace todo. */
    private EdicionCerdaDTO terminar(Cerda cerda, String problemaPrevio) {
        String problema = problemaDeCoherencia(cerda, true);
        // Si la cerda ya venía con datos incoherentes, se deja corregir por partes.
        if (problema != null && problemaPrevio == null) {
            throw new IllegalArgumentException(problema);
        }

        List<Inseminacion> historial = inseminaciones(cerda); // de la más reciente a la más vieja
        for (int i = 0; i < historial.size(); i++) {
            historial.get(i).setNumeroCiclo(historial.size() - i);
        }
        inseminacionRepository.saveAll(historial);
        return mapear(cerda);
    }

    private void marcarFallidasSinParto(Cerda cerda, LocalDate antesDe) {
        Parto parto = ultimoParto(cerda);
        for (Inseminacion ins : inseminaciones(cerda)) {
            boolean sinParto = parto == null || parto.getFechaPartoReal().isBefore(ins.getFechaInseminacion());
            if (sinParto && ins.getFechaInseminacion().isBefore(antesDe)) {
                ins.setExitoso(false);
                inseminacionRepository.save(ins);
            }
        }
    }

    private void marcarRecelos(Inseminacion inseminacion, int recelos) {
        inseminacion.setRecelosValidados(recelos);
        inseminacion.setExitoso(recelos >= 2 ? Boolean.TRUE : null);
        inseminacionRepository.save(inseminacion);
    }

    // ==========================================
    // AUXILIARES
    // ==========================================

    private List<Inseminacion> inseminaciones(Cerda cerda) {
        return inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial());
    }

    private List<Parto> partos(Cerda cerda) {
        return partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(cerda.getSerial());
    }

    private Inseminacion ultimaInseminacion(Cerda cerda) {
        return inseminaciones(cerda).stream().findFirst().orElse(null);
    }

    private Parto ultimoParto(Cerda cerda) {
        return partos(cerda).stream().findFirst().orElse(null);
    }

    private Inseminacion buscarInseminacion(Cerda cerda, Long id) {
        return inseminaciones(cerda).stream().filter(i -> i.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Esa inseminación no existe o no es de esta cerda."));
    }

    private Parto buscarParto(Cerda cerda, Long id) {
        return partos(cerda).stream().filter(p -> p.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Ese parto no existe o no es de esta cerda."));
    }

    private Long idDe(Banda banda) {
        return banda != null ? banda.getId() : null;
    }

    private void exigirBanda(Cerda cerda) {
        if (cerda.getBanda() == null) {
            throw new IllegalArgumentException("La cerda no tiene banda. Asígnala primero en la pestaña Datos.");
        }
    }

    private boolean estaVivo(Lechon lechon) {
        return "VIVO".equals(lechon.getEstado());
    }

    private int perdidas(Parto parto) {
        return parto.getNacidosMuertos() + parto.getSacrificados();
    }

    private void exigirFechaPasada(LocalDate fecha, String nombre) {
        if (fecha == null) throw new IllegalArgumentException("Indica la fecha de " + nombre + ".");
        if (fecha.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La fecha de " + nombre + " no puede ser futura.");
        }
    }

    private String textoONull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private EdicionCerdaDTO mapear(Cerda cerda) {
        return new EdicionCerdaDTO(
                cerdaService.mapearADTO(cerda),
                inseminaciones(cerda).stream().map(i -> new EdicionCerdaDTO.ItemInseminacion(
                        i.getId(), i.getFechaInseminacion(), i.getHorario(), i.getEncargado(),
                        i.getTipoSemen(), i.getCostoInseminacion(), i.getObservaciones(), i.getExitoso())).toList(),
                partos(cerda).stream().map(p -> new EdicionCerdaDTO.ItemParto(
                        p.getId(), p.getFechaPartoReal(), p.getNacidosVivos(), p.getNacidosMuertos(),
                        p.getSacrificados(), p.getMomias(), p.getPesoPromedioNacimiento(), p.getObservaciones(),
                        lechonRepository.findByPartoId(p.getId()).stream().findFirst()
                                .map(l -> l.getLote().getSerialLote()).orElse(null))).toList(),
                desteteService.listarPorCerda(cerda)
        );
    }
}
