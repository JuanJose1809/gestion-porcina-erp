package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.EstadisticaBandaDTO;
import com.finca.gestionfinca.Dto.EstadisticaCerdaDTO;
import com.finca.gestionfinca.Dto.EstadisticaGeneralDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EstadisticaService {

    private final CerdaRepository cerdaRepository;
    private final BandaRepository bandaRepository;
    private final InseminacionRepository inseminacionRepository;
    private final PartoRepository partoRepository;
    private final LoteLechonesRepository loteLechonesRepository;
    private final CerdaService cerdaService;

    @Transactional(readOnly = true)
    public EstadisticaGeneralDTO obtenerEstadisticasGenerales() {
        List<Cerda> cerdasActivas = cerdaRepository.findByFechaEliminacionIsNull();
        List<Banda> todasBandas = bandaRepository.findAll();
        List<LoteLechones> todosLotes = loteLechonesRepository.findAll();
        List<Parto> todosPartos = partoRepository.findAll();

        int totalLechonesLotes = todosLotes.stream().mapToInt(LoteLechones::getCantidadCerdosActual).sum();
        int totalVivos = todosPartos.stream().mapToInt(Parto::getNacidosVivos).sum();
        int totalBajas = todosPartos.stream().mapToInt(this::bajasDe).sum();

        BigDecimal inversionTotal = todosLotes.stream()
                .map(l -> l.getCostoTotalLote() != null ? l.getCostoTotalLote() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Agrupar partos por cerda una sola vez (antes se recorría la lista completa por cada cerda).
        Map<Long, List<Parto>> partosPorCerda = todosPartos.stream()
                .collect(Collectors.groupingBy(p -> p.getCerda().getId()));

        List<EstadisticaBandaDTO> bandasResumen = todasBandas.stream()
                .map(b -> obtenerEstadisticasBanda(b.getId()))
                .toList();

        List<EstadisticaBandaDTO.ResumenCerdaBandaDTO> cerdasResumen = cerdasActivas.stream()
                .map(c -> resumenCerda(c, partosPorCerda.getOrDefault(c.getId(), List.of())))
                .toList();

        return new EstadisticaGeneralDTO(
                cerdasActivas.size(),
                todasBandas.size(),
                todosLotes.size(),
                totalLechonesLotes,
                todosPartos.size(),
                totalVivos,
                totalBajas,
                inversionTotal,
                dividir(inversionTotal, totalLechonesLotes),
                bandasResumen,
                cerdasResumen
        );
    }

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
                cerda.getBanda() != null ? cerda.getBanda().getNombreBanda() : "Sin Banda",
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
                listaPartos
        );
    }

    @Transactional(readOnly = true)
    public EstadisticaBandaDTO obtenerEstadisticasBanda(Long bandaId) {
        Banda banda = bandaRepository.findById(bandaId)
                .orElseThrow(() -> new ResourceNotFoundException("Banda no encontrada: " + bandaId));

        List<Cerda> cerdasBanda = cerdaRepository.findByBandaIdAndFechaEliminacionIsNull(bandaId);
        List<LoteLechones> lotesBanda = loteLechonesRepository.findByBandaId(bandaId);
        List<Parto> partosBanda = partoRepository.findByBandaIdOrderByFechaPartoRealDesc(bandaId);

        int totalCerdosActivos = lotesBanda.stream().mapToInt(LoteLechones::getCantidadCerdosActual).sum();
        int totalVivosBanda = partosBanda.stream().mapToInt(Parto::getNacidosVivos).sum();
        int totalBajasBanda = partosBanda.stream().mapToInt(this::bajasDe).sum();

        BigDecimal gastoTotalBanda = lotesBanda.stream()
                .map(l -> l.getCostoTotalLote() != null ? l.getCostoTotalLote() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<EstadisticaBandaDTO.ResumenLoteDTO> resumenLotes = lotesBanda.stream()
                .map(l -> new EstadisticaBandaDTO.ResumenLoteDTO(
                        l.getId(),
                        l.getSerialLote(),
                        l.getCorralUbicacion(),
                        l.getCantidadCerdosActual(),
                        l.getCostoTotalLote(),
                        l.getCostoPorCerdo()
                ))
                .toList();

        Map<Long, List<Parto>> partosPorCerda = partosBanda.stream()
                .collect(Collectors.groupingBy(p -> p.getCerda().getId()));

        List<EstadisticaBandaDTO.ResumenCerdaBandaDTO> resumenCerdas = cerdasBanda.stream()
                .map(c -> resumenCerda(c, partosPorCerda.getOrDefault(c.getId(), List.of())))
                .toList();

        return new EstadisticaBandaDTO(
                banda.getId(),
                banda.getNombreBanda(),
                cerdasBanda.size(),
                lotesBanda.size(),
                totalCerdosActivos,
                totalVivosBanda,
                totalBajasBanda,
                gastoTotalBanda,
                dividir(gastoTotalBanda, totalCerdosActivos),
                resumenLotes,
                resumenCerdas
        );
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

    private EstadisticaBandaDTO.ResumenCerdaBandaDTO resumenCerda(Cerda c, List<Parto> susPartos) {
        return new EstadisticaBandaDTO.ResumenCerdaBandaDTO(
                c.getSerial(),
                c.getEstado().name(),
                c.getUbicacion(),
                c.getCalidad() != null ? c.getCalidad() : "BUENA",
                susPartos.size(),
                susPartos.stream().mapToInt(Parto::getNacidosVivos).sum(),
                susPartos.stream().mapToInt(this::bajasDe).sum()
        );
    }

    private int bajasDe(Parto p) {
        return p.getNacidosMuertos() + p.getSacrificados() + p.getMomias();
    }

    private boolean tienePartoPosterior(Inseminacion ins, List<Parto> partos) {
        return partos.stream().anyMatch(p -> !p.getFechaPartoReal().isBefore(ins.getFechaInseminacion()));
    }

    private String resultadoInseminacion(Inseminacion ins, List<Parto> partos) {
        if (Boolean.FALSE.equals(ins.getExitoso())) return "❌ Falló Recelo (Repitió calor)";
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
