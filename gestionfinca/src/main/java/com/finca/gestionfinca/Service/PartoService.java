package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.PartoRequestDTO;
import com.finca.gestionfinca.Dto.PartoResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PartoService {

    private final PartoRepository partoRepository;
    private final CerdaRepository cerdaRepository;
    private final BandaRepository bandaRepository;
    private final LoteLechonesRepository loteLechonesRepository;
    private final LechonRepository lechonRepository;
    private final InseminacionRepository inseminacionRepository;
    private final CerdaService cerdaService;

    @Transactional
    public PartoResponseDTO registrarParto(PartoRequestDTO request) {
        Cerda cerda = cerdaService.buscarActiva(request.serialCerda());

        Banda banda = bandaRepository.findById(request.bandaId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + request.bandaId()));

        if (cerda.getEstado() != EstadoCerda.GESTACION && cerda.getEstado() != EstadoCerda.INSEMINADA) {
            throw new IllegalStateException("La cerda debe estar en GESTACIÓN o INSEMINADA para registrar parto.");
        }
        if (request.fechaPartoReal().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La fecha del parto no puede ser futura.");
        }
        List<Inseminacion> historialPrevio = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial());
        if (!historialPrevio.isEmpty() && request.fechaPartoReal().isBefore(historialPrevio.get(0).getFechaInseminacion())) {
            throw new IllegalArgumentException("La fecha del parto no puede ser anterior a la inseminación ("
                    + historialPrevio.get(0).getFechaInseminacion() + ").");
        }

        int vivos = request.nacidosVivos() != null ? request.nacidosVivos() : 0;
        int muertos = request.nacidosMuertos() != null ? request.nacidosMuertos() : 0;
        int sacrificados = request.sacrificados() != null ? request.sacrificados() : 0;
        int momias = request.momias() != null ? request.momias() : 0;
        BigDecimal pesoPromedio = request.pesoPromedioNacimiento() != null ? request.pesoPromedioNacimiento() : BigDecimal.ZERO;

        List<PartoRequestDTO.CriaPartoDTO> crias = request.crias();
        if (crias != null && !crias.isEmpty()) {
            vivos = 0;
            muertos = 0;
            sacrificados = 0;
            momias = 0;
            BigDecimal sumaPesos = BigDecimal.ZERO;
            int conteoPesos = 0;

            for (PartoRequestDTO.CriaPartoDTO cria : crias) {
                String est = cria.estadoNacimiento() != null ? cria.estadoNacimiento().toUpperCase() : "VIVO";
                switch (est) {
                    case "VIVO" -> vivos++;
                    case "NACIDO_MUERTO" -> muertos++;
                    case "SACRIFICADO" -> sacrificados++;
                    case "MOMIA" -> momias++;
                }
                if (cria.peso() != null && cria.peso().compareTo(BigDecimal.ZERO) > 0) {
                    sumaPesos = sumaPesos.add(cria.peso());
                    conteoPesos++;
                }
            }
            pesoPromedio = conteoPesos > 0
                    ? sumaPesos.divide(BigDecimal.valueOf(conteoPesos), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
        }

        int perdidos = muertos + sacrificados;
        if (perdidos >= 3) {
            cerda.setCalidad("BAJA_CALIDAD");
            cerda.setMotivoBajaCalidad("Parto con " + perdidos + " pérdidas (muertos + sacrificados)");
        }

        cerda.setEstado(EstadoCerda.LACTANCIA);
        cerda.setBanda(banda);
        cerdaRepository.save(cerda);

        List<Inseminacion> historial = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial());
        if (!historial.isEmpty() && historial.get(0).getExitoso() == null) {
            historial.get(0).setExitoso(true);
            inseminacionRepository.save(historial.get(0));
        }

        Parto parto = new Parto();
        parto.setCerda(cerda);
        parto.setBanda(banda);
        parto.setFechaPartoReal(request.fechaPartoReal());
        parto.setNacidosVivos(vivos);
        parto.setNacidosMuertos(muertos);
        parto.setSacrificados(sacrificados);
        parto.setMomias(momias);
        parto.setPesoPromedioNacimiento(pesoPromedio);
        parto.setObservaciones(request.observaciones());

        Parto partoGuardado = partoRepository.save(parto);

        // Automatización de Lote por Banda
        LoteLechones loteAbierto = loteLechonesRepository.findByBandaId(banda.getId()).stream()
                .filter(l -> !"CERRADO".equalsIgnoreCase(l.getEstado()))
                .findFirst()
                .orElse(null);

        if (loteAbierto == null) {
            int maxLote = loteLechonesRepository.findAll().stream()
                    .map(LoteLechones::getSerialLote)
                    .filter(s -> s != null && s.toLowerCase().startsWith("lote "))
                    .map(s -> s.substring(5).trim())
                    .filter(n -> n.matches("\\d+"))
                    .mapToInt(Integer::parseInt)
                    .max()
                    .orElse(0);

            loteAbierto = new LoteLechones();
            loteAbierto.setBanda(banda);
            loteAbierto.setSerialLote("Lote " + (maxLote + 1));
            loteAbierto.setCorralUbicacion("En Parideras (" + banda.getNombreBanda() + ")");
            loteAbierto.setCantidadCerdosActual(vivos);
            loteAbierto.setCostoTotalLote(BigDecimal.ZERO);
            loteAbierto.setCostoPorCerdo(BigDecimal.ZERO);
            loteAbierto.setEstado("ABIERTO");
        } else {
            int nuevaCantidad = loteAbierto.getCantidadCerdosActual() + vivos;
            loteAbierto.setCantidadCerdosActual(nuevaCantidad);
            if (nuevaCantidad > 0 && loteAbierto.getCostoTotalLote() != null) {
                loteAbierto.setCostoPorCerdo(
                        loteAbierto.getCostoTotalLote().divide(BigDecimal.valueOf(nuevaCantidad), 2, RoundingMode.HALF_UP)
                );
            }
        }

        long cerdasPendientesEnBanda = cerdaRepository.findByBandaIdAndFechaEliminacionIsNull(banda.getId()).stream()
                .filter(c -> c.getEstado() == EstadoCerda.INSEMINADA || c.getEstado() == EstadoCerda.GESTACION)
                .count();

        if (cerdasPendientesEnBanda == 0) {
            loteAbierto.setEstado("CERRADO");
        }
        LoteLechones loteGuardado = loteLechonesRepository.save(loteAbierto);

        // Guardar cada lechón vivo individualmente en el lote
        if (crias != null && !crias.isEmpty()) {
            List<Lechon> nuevosLechones = new ArrayList<>();
            for (PartoRequestDTO.CriaPartoDTO cria : crias) {
                String est = cria.estadoNacimiento() != null ? cria.estadoNacimiento().toUpperCase() : "VIVO";
                if ("VIVO".equals(est)) {
                    Lechon lechon = new Lechon();
                    lechon.setLote(loteGuardado);
                    lechon.setParto(partoGuardado);
                    lechon.setGenero(cria.genero() != null ? cria.genero().toUpperCase() : "MACHO");
                    lechon.setPesoActual(cria.peso() != null ? cria.peso() : BigDecimal.ONE);
                    lechon.setEstado("VIVO");
                    nuevosLechones.add(lechon);
                }
            }
            if (!nuevosLechones.isEmpty()) {
                lechonRepository.saveAll(nuevosLechones);
            }
        }

        return mapearADTO(partoGuardado);
    }

    @Transactional(readOnly = true)
    public List<PartoResponseDTO> obtenerPartosPorCerda(String serial) {
        return partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(serial)
                .stream()
                .map(this::mapearADTO)
                .toList();
    }

    private PartoResponseDTO mapearADTO(Parto p) {
        int totalNacidos = p.getNacidosVivos() + p.getNacidosMuertos() + p.getSacrificados() + p.getMomias();
        return new PartoResponseDTO(
                p.getId(),
                p.getCerda().getSerial(),
                p.getBanda().getId(),
                p.getBanda().getNombreBanda(),
                p.getFechaPartoReal(),
                p.getNacidosVivos(),
                p.getNacidosMuertos(),
                p.getSacrificados(),
                p.getMomias(),
                totalNacidos,
                p.getPesoPromedioNacimiento(),
                p.getObservaciones(),
                p.getFechaVacunaParvo(),
                p.getFechaVacunaVirvaguet(),
                p.getFechaDesteteEstimado()
        );
    }
}