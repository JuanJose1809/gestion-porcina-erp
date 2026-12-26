package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.EstadisticaCerdaDTO;
import com.finca.gestionfinca.Dto.EstadisticaLoteDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class EstadisticaService {

    private final CerdaRepository cerdaRepository;
    private final InseminacionRepository inseminacionRepository;
    private final PartoRepository partoRepository;
    private final LoteLechonesRepository loteLechonesRepository;
    private final LechonRepository lechonRepository;
    private final DesteteRepository desteteRepository;
    private final CerdaService cerdaService;
    private final DesteteService desteteService;

    @Transactional(readOnly = true)
    public EstadisticaCerdaDTO obtenerEstadisticasCerda(String serial) {
        Cerda cerda = cerdaService.buscarPorSerial(serial);

        List<Inseminacion> inseminaciones = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial());
        List<Parto> partos = partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(cerda.getSerial());

        // 1. Inseminaciones
        int totalInseminaciones = inseminaciones.size();
        int inseminacionesFallidas = (int) inseminaciones.stream()
                .filter(ins -> Boolean.FALSE.equals(ins.getExitoso()))
                .count();
        int inseminacionesExitosas = (int) inseminaciones.stream()
                .filter(ins -> !Boolean.FALSE.equals(ins.getExitoso()))
                .filter(ins -> Boolean.TRUE.equals(ins.getExitoso()) || tienePartoPosterior(ins, partos))
                .count();

        // 2. Partos y crías
        int totalPartos = partos.size();
        int totalVivos = partos.stream().mapToInt(Parto::getNacidosVivos).sum();
        int totalMuertos = partos.stream().mapToInt(Parto::getNacidosMuertos).sum();
        int totalSacrificados = partos.stream().mapToInt(Parto::getSacrificados).sum();
        int totalMomias = partos.stream().mapToInt(Parto::getMomias).sum();
        int totalBajas = totalMuertos + totalSacrificados + totalMomias;
        int totalCriasNacidas = totalVivos + totalBajas;
        int muertosPorMadre = cerda.getLechonesMuertosPorMadre() != null ? cerda.getLechonesMuertosPorMadre() : 0;

        // 3. Porcentajes (antes estaban en 0: el TODO nunca se completó)
        BigDecimal porcentajeEfectividad = porcentaje(inseminacionesExitosas, totalInseminaciones);
        BigDecimal porcentajeSupervivencia = porcentaje(totalVivos, totalCriasNacidas);
        BigDecimal porcentajeMortalidad = porcentaje(totalBajas, totalCriasNacidas);

        // 4. Promedios
        BigDecimal promedioTotalNacidos = dividir(BigDecimal.valueOf(totalCriasNacidas), totalPartos);
        BigDecimal promedioVivos = dividir(BigDecimal.valueOf(totalVivos), totalPartos);
        BigDecimal promedioBajas = dividir(BigDecimal.valueOf(totalBajas), totalPartos);
        BigDecimal promedioMuertosPorMadre = dividir(BigDecimal.valueOf(muertosPorMadre), totalPartos);

        List<Parto> partosConPeso = partos.stream()
                .filter(p -> p.getPesoPromedioNacimiento() != null && p.getPesoPromedioNacimiento().signum() > 0)
                .toList();
        BigDecimal sumaPesos = partosConPeso.stream()
                .map(Parto::getPesoPromedioNacimiento)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pesoPromedioGeneral = dividir(sumaPesos, partosConPeso.size());

        List<EstadisticaCerdaDTO.ItemInseminacionDTO> listaIns = inseminaciones.stream()
                .map(ins -> new EstadisticaCerdaDTO.ItemInseminacionDTO(
                        ins.getFechaInseminacion(),
                        ins.getHorario(),
                        ins.getEncargado(),
                        ins.getTipoSemen(),
                        ins.getCostoInseminacion(),
                        ins.getObservaciones() != null ? ins.getObservaciones() : "-",
                        ins.getFechaPartoEstimado(),
                        resultadoInseminacion(ins, partos)
                ))
                .toList();

        List<EstadisticaCerdaDTO.ItemPartoDTO> listaPartos = partos.stream()
                .map(p -> new EstadisticaCerdaDTO.ItemPartoDTO(
                        p.getFechaPartoReal(),
                        p.getNacidosVivos(),
                        p.getNacidosMuertos(),
                        p.getSacrificados(),
                        p.getMomias(),
                        p.getPesoPromedioNacimiento() != null ? p.getPesoPromedioNacimiento() : BigDecimal.ZERO,
                        p.getObservaciones() != null && !p.getObservaciones().isBlank() ? p.getObservaciones() : "-"
                ))
                .toList();

        return new EstadisticaCerdaDTO(
                cerda.getSerial(),
                cerda.getBanda() != null ? cerda.getBanda().getNombreBanda() : "Sin banda",
                cerda.getUbicacion(),
                cerda.getEstado().name(),
                cerda.getCalidad() != null ? cerda.getCalidad() : "BUENA",
                cerda.getMotivoBajaCalidad(),
                totalInseminaciones,
                inseminacionesExitosas,
                inseminacionesFallidas,
                totalPartos,
                totalCriasNacidas,
                totalVivos,
                totalBajas,
                totalMuertos,
                totalSacrificados,
                totalMomias,
                muertosPorMadre,
                porcentajeEfectividad,
                porcentajeSupervivencia,
                porcentajeMortalidad,
                promedioTotalNacidos,
                promedioVivos,
                promedioBajas,
                pesoPromedioGeneral,
                promedioMuertosPorMadre,
                listaIns,
                listaPartos,
                cerda.getPartosPrevios() != null ? cerda.getPartosPrevios() : 0,
                muertesDeLaMadre(cerda, partos),
                desteteService.listarPorCerda(cerda)
        );
    }

    @Transactional(readOnly = true)
    public EstadisticaLoteDTO obtenerEstadisticasLote(Long loteId) {
        LoteLechones lote = loteLechonesRepository.findById(loteId)
                .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado: " + loteId));
        List<Lechon> lechones = lechonRepository.findByLoteId(loteId);

        Map<String, Integer> nacidos = new TreeMap<>();
        Map<String, Integer> muertos = new HashMap<>();
        Map<String, Integer> muertesPorCausa = new LinkedHashMap<>();
        for (CausaMuerte causa : CausaMuerte.values()) muertesPorCausa.put(causa.name(), 0);
        for (Lechon l : lechones) {
            if (l.getParto() == null) continue;
            String madre = l.getParto().getCerda().getSerial();
            nacidos.merge(madre, 1, Integer::sum);
            if ("VIVO".equals(l.getEstado())) continue;
            muertos.merge(madre, 1, Integer::sum);
            if (l.getCausaMuerte() != null) muertesPorCausa.merge(l.getCausaMuerte().name(), 1, Integer::sum);
        }

        return new EstadisticaLoteDTO(
                lote.getId(),
                lote.getSerialLote(),
                lote.getBanda().getNombreBanda(),
                lote.getCorralUbicacion(),
                lote.getEstado() != null ? lote.getEstado() : "ABIERTO",
                lote.getCantidadCerdosActual(),
                lote.getCostoTotalLote(),
                lote.getCostoPorCerdo(),
                pesaje(lechones.stream().map(Lechon::getPesoNacimiento)),
                pesaje(lechones.stream().map(Lechon::getPesoDestete)),
                muertesPorCausa,
                nacidos.entrySet().stream().map(e -> new EstadisticaLoteDTO.MadreDTO(
                        e.getKey(), e.getValue(), muertos.getOrDefault(e.getKey(), 0))).toList(),
                desteteRepository.findByLoteIdOrderByFechaDesteteDesc(loteId).stream().map(desteteService::mapear).toList()
        );
    }

    @Transactional(readOnly = true)
    public EstadisticaLoteDTO.PesajeDTO pesajeNacimiento(Long loteId) {
        return pesaje(lechonRepository.findByLoteId(loteId).stream().map(Lechon::getPesoNacimiento));
    }

    @Transactional(readOnly = true)
    public EstadisticaLoteDTO.PesajeDTO pesajeDestete(Long loteId) {
        return pesaje(lechonRepository.findByLoteId(loteId).stream().map(Lechon::getPesoDestete));
    }

    private EstadisticaLoteDTO.PesajeDTO pesaje(Stream<BigDecimal> pesos) {
        List<BigDecimal> validos = pesos.filter(Objects::nonNull).toList();
        BigDecimal total = validos.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new EstadisticaLoteDTO.PesajeDTO(validos.size(), total, dividir(total, validos.size()));
    }

    /** Muertes que cuentan para esta cerda, por causa. Los accidentes no cuentan. */
    private Map<String, Integer> muertesDeLaMadre(Cerda cerda, List<Parto> partos) {
        Set<Lechon> candidatos = new LinkedHashSet<>(lechonRepository.findByCerdaActualId(cerda.getId()));
        if (!partos.isEmpty()) {
            candidatos.addAll(lechonRepository.findByPartoIdIn(partos.stream().map(Parto::getId).toList()));
        }
        Map<String, Integer> conteo = new LinkedHashMap<>();
        for (CausaMuerte causa : CausaMuerte.values()) {
            if (causa.afectaMadre()) conteo.put(causa.name(), 0);
        }
        for (Lechon l : candidatos) {
            if (l.getCausaMuerte() == null || !l.getCausaMuerte().afectaMadre()) continue;
            Cerda responsable = LechonService.madreResponsable(l);
            if (responsable != null && responsable.getId().equals(cerda.getId())) {
                conteo.merge(l.getCausaMuerte().name(), 1, Integer::sum);
            }
        }
        return conteo;
    }

    @Transactional
    public void actualizarCalidadCerda(String serial, String calidad, String motivo) {
        if (calidad == null || calidad.isBlank()) {
            throw new IllegalArgumentException("Debe indicar la calidad.");
        }
        Cerda cerda = cerdaService.buscarActiva(serial);
        cerda.setCalidad(calidad.trim().toUpperCase());
        cerda.setMotivoBajaCalidad(motivo != null && !motivo.isBlank() ? motivo.trim() : null);
        cerdaRepository.save(cerda);
    }

    // ==========================================
    // AUXILIARES
    // ==========================================

    private boolean tienePartoPosterior(Inseminacion ins, List<Parto> partos) {
        return partos.stream().anyMatch(p -> !p.getFechaPartoReal().isBefore(ins.getFechaInseminacion()));
    }

    private String resultadoInseminacion(Inseminacion ins, List<Parto> partos) {
        if (Boolean.FALSE.equals(ins.getExitoso())) return "❌ Fallo";
        return tienePartoPosterior(ins, partos) ? "✅ Parió" : "⏳ En curso";
    }

    /** (parte * 100) / total con 2 decimales. Si total es 0 devuelve 0 en vez de reventar. */
    private BigDecimal porcentaje(int parte, int total) {
        if (total == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(parte * 100L).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal dividir(BigDecimal valor, int divisor) {
        if (divisor == 0) return BigDecimal.ZERO;
        return valor.divide(BigDecimal.valueOf(divisor), 2, RoundingMode.HALF_UP);
    }
}
