package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.CerdaRequestDTO;
import com.finca.gestionfinca.Dto.CerdaResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CerdaService {

    /** Días que una cerda permanece en la papelera antes de borrarse definitivamente. */
    public static final int DIAS_EN_PAPELERA = 15;

    private final CerdaRepository cerdaRepository;
    private final BandaRepository bandaRepository;
    private final InseminacionRepository inseminacionRepository;
    private final PartoRepository partoRepository;
    private final LoteLechonesRepository loteLechonesRepository;
    private final LechonRepository lechonRepository;

    // ==========================================
    // CONSULTAS
    // ==========================================

    @Transactional(readOnly = true)
    public List<CerdaResponseDTO> obtenerTodasLasCerdas() {
        return cerdaRepository.findByFechaEliminacionIsNull().stream()
                .map(this::mapearADTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public CerdaResponseDTO obtenerPorSerial(String serial) {
        return mapearADTO(buscarPorSerial(serial));
    }

    // ==========================================
    // REGISTRO Y EDICIÓN
    // ==========================================

    @Transactional
    public CerdaResponseDTO registrarCerda(CerdaRequestDTO request) {
        return mapearADTO(crearCerda(request));
    }

    /** Crea y guarda la entidad. Lo usa también el registro completo (RegistroCerdaService). */
    @Transactional
    public Cerda crearCerda(CerdaRequestDTO request) {
        String serialLimpio = request.serial().trim().toUpperCase();
        String ubicacionLimpia = normalizarUbicacion(request.ubicacion());

        cerdaRepository.findBySerial(serialLimpio).ifPresent(existente -> {
            if (existente.estaEnPapelera()) {
                throw new IllegalArgumentException("La cerda " + serialLimpio
                        + " está en la papelera. Restáurala desde la Papelera en vez de crearla de nuevo.");
            }
            throw new IllegalArgumentException("Ya existe una cerda registrada con el serial: " + serialLimpio);
        });

        validarUbicacion(ubicacionLimpia);
        validarUbicacionDisponible(ubicacionLimpia, null);

        Banda banda = buscarBanda(request.bandaId());

        Cerda cerda = new Cerda();
        cerda.setSerial(serialLimpio);
        cerda.setUbicacion(ubicacionLimpia);
        cerda.setEstado(request.estado());
        cerda.setCalidad(request.calidad() != null ? request.calidad() : "BUENA");
        cerda.setMotivoBajaCalidad(request.motivoBajaCalidad());
        cerda.setBanda(banda);
        cerda.setLechonesMuertosPorMadre(0);

        if (request.estado() == EstadoCerda.CON_PRODUCTO) {
            cerda.setFechaInicioProducto(LocalDate.now());
        } else if (request.estado() == EstadoCerda.EN_CALOR) {
            cerda.setFechaInicioCalor(LocalDate.now());
        }

        return cerdaRepository.save(cerda);
    }

    @Transactional
    public CerdaResponseDTO actualizarCerda(String serial, CerdaRequestDTO request) {
        Cerda cerda = buscarActiva(serial);

        String ubicacionLimpia = normalizarUbicacion(request.ubicacion());
        validarUbicacion(ubicacionLimpia);
        validarUbicacionDisponible(ubicacionLimpia, cerda.getUbicacion());

        cerda.setUbicacion(ubicacionLimpia);
        cerda.setEstado(request.estado());
        cerda.setCalidad(request.calidad());
        cerda.setMotivoBajaCalidad(request.motivoBajaCalidad());
        cerda.setBanda(buscarBanda(request.bandaId()));

        return mapearADTO(cerdaRepository.save(cerda));
    }

    // ==========================================
    // CICLO: PRODUCTO, CALOR, RECELOS, DESTETE
    // ==========================================

    @Transactional
    public CerdaResponseDTO iniciarProducto(String serial, LocalDate fechaInicio) {
        Cerda cerda = buscarActiva(serial);

        if (cerda.getEstado() != EstadoCerda.VACIA) {
            throw new IllegalStateException("Solo se puede aplicar producto a cerdas VACÍAS. Estado actual: " + cerda.getEstado());
        }
        validarFechaNoFutura(fechaInicio, "inicio del producto");

        cerda.setEstado(EstadoCerda.CON_PRODUCTO);
        cerda.setFechaInicioProducto(fechaInicio != null ? fechaInicio : LocalDate.now());
        cerda.setFechaInicioCalor(null);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO detenerProductoYEntrarEnCalor(String serial, LocalDate fechaFinProducto) {
        Cerda cerda = buscarActiva(serial);

        if (cerda.getEstado() != EstadoCerda.CON_PRODUCTO) {
            throw new IllegalStateException("La cerda no tiene un producto activo para suspender.");
        }
        validarFechaNoFutura(fechaFinProducto, "fin del producto");
        LocalDate fechaCalor = fechaFinProducto != null ? fechaFinProducto : LocalDate.now();
        if (cerda.getFechaInicioProducto() != null && fechaCalor.isBefore(cerda.getFechaInicioProducto())) {
            throw new IllegalArgumentException("La fecha en que se dejó el producto no puede ser anterior a cuando empezó ("
                    + cerda.getFechaInicioProducto() + ").");
        }

        cerda.setEstado(EstadoCerda.EN_CALOR);
        cerda.setFechaInicioCalor(fechaCalor);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    /** Marca directamente en calor (cerda que entró en calor sin producto, o registro inicial). */
    @Transactional
    public Cerda marcarEnCalor(Cerda cerda, LocalDate fechaCalor) {
        validarFechaNoFutura(fechaCalor, "entrada en calor");
        cerda.setEstado(EstadoCerda.EN_CALOR);
        cerda.setFechaInicioCalor(fechaCalor != null ? fechaCalor : LocalDate.now());
        return cerdaRepository.save(cerda);
    }

    @Transactional
    public CerdaResponseDTO cancelarCalorPorError(String serial) {
        Cerda cerda = buscarActiva(serial);

        if (cerda.getEstado() != EstadoCerda.EN_CALOR) {
            throw new IllegalStateException("La cerda no está en estado EN_CALOR.");
        }

        cerda.setEstado(cerda.getFechaInicioProducto() != null ? EstadoCerda.CON_PRODUCTO : EstadoCerda.VACIA);
        cerda.setFechaInicioCalor(null);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO registrarRecelo(String serial, boolean quedoPrenada, Long nuevaBandaId) {
        Cerda cerda = buscarActiva(serial);

        if (cerda.getEstado() != EstadoCerda.INSEMINADA && cerda.getEstado() != EstadoCerda.GESTACION) {
            throw new IllegalStateException("Solo se puede validar recelo en cerdas INSEMINADAS o en GESTACIÓN.");
        }

        List<Inseminacion> historial = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial());
        if (historial.isEmpty()) {
            throw new IllegalStateException("La cerda no tiene ninguna inseminación registrada.");
        }

        Inseminacion ultima = historial.get(0);
        int actual = ultima.getRecelosValidados() != null ? ultima.getRecelosValidados() : 0;
        if (actual >= 2 && quedoPrenada) {
            throw new IllegalStateException("Los dos recelos de esta inseminación ya fueron validados.");
        }

        if (quedoPrenada) {
            ultima.setRecelosValidados(actual + 1);
            if (ultima.getRecelosValidados() >= 2) {
                ultima.setExitoso(true);
            }
            cerda.setEstado(EstadoCerda.GESTACION);
        } else {
            // Repitió calor: no quedó preñada. Se pasa a otra banda (si se indicó) y vuelve a VACÍA.
            ultima.setExitoso(false);
            if (nuevaBandaId != null) {
                cerda.setBanda(buscarBanda(nuevaBandaId));
            }
            cerda.setEstado(EstadoCerda.VACIA);
            cerda.setFechaInicioProducto(null);
            cerda.setFechaInicioCalor(null);
        }
        inseminacionRepository.save(ultima);

        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO trasladarUbicacion(String serial, String nuevaUbicacion) {
        Cerda cerda = buscarActiva(serial);

        String ubicacionLimpia = normalizarUbicacion(nuevaUbicacion);
        validarUbicacion(ubicacionLimpia);
        validarUbicacionDisponible(ubicacionLimpia, cerda.getUbicacion());

        cerda.setUbicacion(ubicacionLimpia);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO cambiarBanda(String serial, Long nuevaBandaId) {
        Cerda cerda = buscarActiva(serial);
        cerda.setBanda(buscarBanda(nuevaBandaId));
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO destetarCerda(String serial, String nuevoCorral) {
        Cerda cerda = buscarActiva(serial);

        if (cerda.getEstado() != EstadoCerda.LACTANCIA) {
            throw new IllegalStateException("Solo se puede destetar una cerda que esté en estado LACTANCIA.");
        }

        String corralLimpio = normalizarUbicacion(nuevoCorral);
        if (!corralLimpio.startsWith("CORRAL")) {
            throw new IllegalArgumentException("Al destetar, la madre debe pasar a un CORRAL (1-200), no a una paridera.");
        }
        validarUbicacion(corralLimpio);
        validarUbicacionDisponible(corralLimpio, cerda.getUbicacion());

        cerda.setEstado(EstadoCerda.VACIA);
        cerda.setUbicacion(corralLimpio);
        cerda.setFechaInicioProducto(null);
        cerda.setFechaInicioCalor(null);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    /** Suma un lechón muerto por culpa de la madre (aplastado, mordido...). */
    @Transactional
    public void registrarLechonMuertoPorMadre(String serial) {
        Cerda cerda = buscarPorSerial(serial);
        int actuales = cerda.getLechonesMuertosPorMadre() != null ? cerda.getLechonesMuertosPorMadre() : 0;
        cerda.setLechonesMuertosPorMadre(actuales + 1);
        cerdaRepository.save(cerda);
    }

    // ==========================================
    // PAPELERA
    // ==========================================

    /** "Eliminar" ya no borra: manda la cerda a la papelera por 15 días. */
    @Transactional
    public CerdaResponseDTO enviarAPapelera(String serial) {
        Cerda cerda = buscarActiva(serial);
        cerda.setFechaEliminacion(LocalDate.now());
        log.info("Cerda {} enviada a la papelera. Se borrará definitivamente el {}",
                cerda.getSerial(), cerda.getFechaEliminacion().plusDays(DIAS_EN_PAPELERA));
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional(readOnly = true)
    public List<CerdaResponseDTO> listarPapelera() {
        // Las vencidas no se muestran aunque la limpieza automática todavía no haya pasado.
        LocalDate limite = LocalDate.now().minusDays(DIAS_EN_PAPELERA);
        return cerdaRepository.findByFechaEliminacionIsNotNullOrderByFechaEliminacionDesc().stream()
                .filter(c -> c.getFechaEliminacion().isAfter(limite))
                .map(this::mapearADTO)
                .toList();
    }

    /**
     * Saca la cerda de la papelera. Si mientras tanto otra cerda ocupó su corral o paridera,
     * hay que indicar una ubicación nueva.
     */
    @Transactional
    public CerdaResponseDTO restaurarCerda(String serial, String nuevaUbicacion) {
        Cerda cerda = buscarPorSerial(serial);
        if (!cerda.estaEnPapelera()) {
            throw new IllegalStateException("La cerda " + serial + " no está en la papelera.");
        }
        if (!cerda.getFechaEliminacion().isAfter(LocalDate.now().minusDays(DIAS_EN_PAPELERA))) {
            throw new IllegalStateException("La cerda " + serial + " ya cumplió " + DIAS_EN_PAPELERA
                    + " días en la papelera y no se puede restaurar.");
        }

        String ubicacionFinal = (nuevaUbicacion != null && !nuevaUbicacion.isBlank())
                ? normalizarUbicacion(nuevaUbicacion)
                : cerda.getUbicacion();
        validarUbicacion(ubicacionFinal);

        if (cerdaRepository.existsByUbicacionIgnoreCaseAndFechaEliminacionIsNull(ubicacionFinal)) {
            throw new IllegalArgumentException("La ubicación " + ubicacionFinal
                    + " ya está ocupada por otra cerda. Elige otra ubicación para restaurarla.");
        }

        cerda.setUbicacion(ubicacionFinal);
        cerda.setFechaEliminacion(null);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    /** Borrado real e irreversible. Solo para cerdas que ya están en la papelera. */
    @Transactional
    public void eliminarDefinitivamente(String serial) {
        Cerda cerda = buscarPorSerial(serial);
        if (!cerda.estaEnPapelera()) {
            throw new IllegalStateException("Primero envía la cerda a la papelera. Solo se borra definitivamente desde allí.");
        }
        borrarConHistorial(cerda);
    }

    /** Borra las cerdas que llevan 15 días o más en la papelera. Devuelve cuántas borró. */
    @Transactional
    public int purgarPapeleraVencida() {
        LocalDate limite = LocalDate.now().minusDays(DIAS_EN_PAPELERA);
        List<Cerda> vencidas = cerdaRepository.findByFechaEliminacionLessThanEqual(limite);
        vencidas.forEach(this::borrarConHistorial);
        if (!vencidas.isEmpty()) {
            log.info("Papelera: {} cerda(s) borradas definitivamente por cumplir {} días.", vencidas.size(), DIAS_EN_PAPELERA);
        }
        return vencidas.size();
    }

    private void borrarConHistorial(Cerda cerda) {
        String serial = cerda.getSerial();
        Long bandaId = cerda.getBanda() != null ? cerda.getBanda().getId() : null;

        // 1. Partos y los lechones que salieron de esos partos
        List<Parto> partosCerda = partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(serial);
        if (!partosCerda.isEmpty()) {
            Set<Long> partoIds = partosCerda.stream().map(Parto::getId).collect(Collectors.toSet());
            lechonRepository.deleteAll(lechonRepository.findByPartoIdIn(partoIds));
            partoRepository.deleteAll(partosCerda);
        }

        // 2. Inseminaciones
        inseminacionRepository.deleteAll(inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(serial));

        // 3. La cerda
        cerdaRepository.delete(cerda);
        cerdaRepository.flush();

        // 4. Si la banda quedó sin partos, sus lotes quedaron vacíos: se limpian.
        if (bandaId != null && !partoRepository.existsByBandaId(bandaId)) {
            List<LoteLechones> lotesBanda = loteLechonesRepository.findByBandaId(bandaId);
            for (LoteLechones lote : lotesBanda) {
                lechonRepository.deleteAll(lechonRepository.findByLoteId(lote.getId()));
            }
            loteLechonesRepository.deleteAll(lotesBanda);
        }
        log.info("Cerda {} borrada definitivamente con todo su historial.", serial);
    }

    // ==========================================
    // AUXILIARES
    // ==========================================

    public Cerda buscarPorSerial(String serial) {
        String limpio = serial == null ? "" : serial.trim().toUpperCase();
        return cerdaRepository.findBySerial(limpio)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + limpio));
    }

    /** Busca una cerda que NO esté en la papelera. Las de la papelera no se pueden modificar. */
    public Cerda buscarActiva(String serial) {
        Cerda cerda = buscarPorSerial(serial);
        if (cerda.estaEnPapelera()) {
            throw new IllegalStateException("La cerda " + cerda.getSerial() + " está en la papelera. Restáurala primero.");
        }
        return cerda;
    }

    private Banda buscarBanda(Long bandaId) {
        if (bandaId == null) {
            throw new IllegalArgumentException("Debe indicar la banda.");
        }
        return bandaRepository.findById(bandaId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + bandaId));
    }

    private void validarFechaNoFutura(LocalDate fecha, String nombreCampo) {
        if (fecha != null && fecha.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La fecha de " + nombreCampo + " no puede ser futura.");
        }
    }

    public static String normalizarUbicacion(String ubicacion) {
        if (ubicacion == null) return "";
        String limpia = ubicacion.trim().toUpperCase().replaceAll("\\s+", " ");
        if (limpia.matches("^CORRAL\\d+$")) return limpia.replace("CORRAL", "CORRAL ");
        if (limpia.matches("^PARIDERA\\d+$")) return limpia.replace("PARIDERA", "PARIDERA ");
        return limpia;
    }

    /** Solo se aceptan CORRAL 1..200 y PARIDERA 1..40 (antes el backend aceptaba cualquier texto). */
    private void validarUbicacion(String ubicacion) {
        java.util.regex.Matcher corral = java.util.regex.Pattern.compile("^CORRAL (\\d+)$").matcher(ubicacion);
        java.util.regex.Matcher paridera = java.util.regex.Pattern.compile("^PARIDERA (\\d+)$").matcher(ubicacion);
        boolean corralValido = corral.matches() && enRango(corral.group(1), 1, 200);
        boolean parideraValida = paridera.matches() && enRango(paridera.group(1), 1, 40);
        if (!corralValido && !parideraValida) {
            throw new IllegalArgumentException("Ubicación inválida: '" + ubicacion + "'. Use CORRAL 1-200 o PARIDERA 1-40.");
        }
    }

    private boolean enRango(String numero, int min, int max) {
        int n = Integer.parseInt(numero);
        return n >= min && n <= max;
    }

    private void validarUbicacionDisponible(String ubicacionDestino, String ubicacionActual) {
        String destinoNorm = normalizarUbicacion(ubicacionDestino);
        if (destinoNorm.equalsIgnoreCase(normalizarUbicacion(ubicacionActual))) return;
        if (cerdaRepository.existsByUbicacionIgnoreCaseAndFechaEliminacionIsNull(destinoNorm)) {
            throw new IllegalArgumentException("La ubicación " + destinoNorm + " ya está ocupada por otra cerda.");
        }
    }

    public CerdaResponseDTO mapearADTO(Cerda cerda) {
        int recelosValidados = 0;
        LocalDate fechaUltimaInseminacion = null;
        LocalDate fechaPartoEstimado = null;

        if (cerda.getEstado() == EstadoCerda.INSEMINADA || cerda.getEstado() == EstadoCerda.GESTACION) {
            List<Inseminacion> historial = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial());
            if (!historial.isEmpty()) {
                Inseminacion ultima = historial.get(0);
                recelosValidados = ultima.getRecelosValidados() != null ? ultima.getRecelosValidados() : 0;
                fechaUltimaInseminacion = ultima.getFechaInseminacion();
                fechaPartoEstimado = ultima.getFechaPartoEstimado();
            }
        }

        return new CerdaResponseDTO(
                cerda.getId(),
                cerda.getSerial(),
                cerda.getUbicacion(),
                cerda.getEstado(),
                cerda.getCalidad(),
                cerda.getMotivoBajaCalidad(),
                cerda.getBanda() != null ? cerda.getBanda().getId() : null,
                cerda.getBanda() != null ? cerda.getBanda().getNombreBanda() : "Sin Banda",
                cerda.getFechaInicioProducto(),
                cerda.getFechaInicioCalor(),
                recelosValidados,
                fechaUltimaInseminacion,
                fechaPartoEstimado,
                cerda.getFechaEliminacion(),
                cerda.getFechaEliminacion() != null ? cerda.getFechaEliminacion().plusDays(DIAS_EN_PAPELERA) : null
        );
    }
}
