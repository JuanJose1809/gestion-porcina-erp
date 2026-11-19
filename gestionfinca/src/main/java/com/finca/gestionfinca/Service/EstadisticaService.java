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
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EstadisticaService {

    private final CerdaRepository cerdaRepository;
    private final BandaRepository bandaRepository;
    private final InseminacionRepository inseminacionRepository;
    private final PartoRepository partoRepository;
    private final LoteLechonesRepository loteLechonesRepository;

    @Transactional(readOnly = true)
    public EstadisticaGeneralDTO obtenerEstadisticasGenerales() {
        List<Cerda> todasCerdas = cerdaRepository.findAll();
        List<Banda> todasBandas = bandaRepository.findAll();
        List<LoteLechones> todosLotes = loteLechonesRepository.findAll();
        List<Parto> todosPartos = partoRepository.findAll();

        int totalLechonesLotes = todosLotes.stream().mapToInt(LoteLechones::getCantidadCerdosActual).sum();
        int totalVivos = todosPartos.stream().mapToInt(Parto::getNacidosVivos).sum();
        int totalBajas = todosPartos.stream()
                .mapToInt(p -> p.getNacidosMuertos() + p.getSacrificados() + p.getMomias())
                .sum();

        BigDecimal inversionTotal = todosLotes.stream()
                .map(l -> l.getCostoTotalLote() != null ? l.getCostoTotalLote() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal costoPromedioGlobal = totalLechonesLotes > 0
                ? inversionTotal.divide(BigDecimal.valueOf(totalLechonesLotes), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<EstadisticaBandaDTO> bandasResumen = todasBandas.stream()
                .map(b -> obtenerEstadisticasBanda(b.getId()))
                .toList();

        List<EstadisticaBandaDTO.ResumenCerdaBandaDTO> cerdasResumen = todasCerdas.stream()
                .map(c -> {
                    List<Parto> susPartos = todosPartos.stream()
                            .filter(p -> p.getCerda().getId().equals(c.getId()))
                            .toList();
                    int vivos = susPartos.stream().mapToInt(Parto::getNacidosVivos).sum();
                    int bajas = susPartos.stream()
                            .mapToInt(p -> p.getNacidosMuertos() + p.getSacrificados() + p.getMomias())
                            .sum();
                    return new EstadisticaBandaDTO.ResumenCerdaBandaDTO(
                            c.getSerial(),
                            c.getEstado().name(),
                            c.getUbicacion(),
                            c.getCalidad() != null ? c.getCalidad() : "BUENA",
                            susPartos.size(),
                            vivos,
                            bajas
                    );
                })
                .toList();

        return new EstadisticaGeneralDTO(
                todasCerdas.size(),
                todasBandas.size(),
                todosLotes.size(),
                totalLechonesLotes,
                todosPartos.size(),
                totalVivos,
                totalBajas,
                inversionTotal,
                costoPromedioGlobal,
                bandasResumen,
                cerdasResumen
        );
    }

    @Transactional(readOnly = true)
    public EstadisticaCerdaDTO obtenerEstadisticasCerda(String serial) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));

        List<Inseminacion> inseminaciones = inseminacionRepository
                .findByCerdaSerialOrderByFechaInseminacionDesc(serial);

        List<Parto> partos = partoRepository
                .findByCerdaSerialOrderByFechaPartoRealDesc(serial);

        // 1. Cantidades de inseminaciones
        int totalInseminaciones = inseminaciones.size();
        int inseminacionesFallidas = (int) inseminaciones.stream()
                .filter(ins -> Boolean.FALSE.equals(ins.getExitoso()))
                .count();
        int inseminacionesExitosas = (int) inseminaciones.stream()
                .filter(ins -> Boolean.TRUE.equals(ins.getExitoso()) ||
                        partos.stream().anyMatch(p -> !p.getFechaPartoReal().isBefore(ins.getFechaInseminacion())))
                .count();

        // 2. Cantidades de partos y crías
        int totalPartos = partos.size();
        int totalVivos = partos.stream().mapToInt(Parto::getNacidosVivos).sum();
        int totalMuertos = partos.stream().mapToInt(Parto::getNacidosMuertos).sum();
        int totalSacrificados = partos.stream().mapToInt(Parto::getSacrificados).sum();
        int totalMomias = partos.stream().mapToInt(Parto::getMomias).sum();
        int totalBajas = totalMuertos + totalSacrificados + totalMomias;
        int totalCriasNacidas = totalVivos + totalBajas;

        // TODO (COMPLETA ESTA LÓGICA CON BigDecimal, 2 decimales, RoundingMode.HALF_UP y control de división por cero):
        // - porcentajeEfectividadInseminacion = (inseminacionesExitosas * 100) / totalInseminaciones
        // - porcentajeSupervivencia = (totalVivos * 100) / totalCriasNacidas
        // - porcentajeMortalidad = (totalBajas * 100) / totalCriasNacidas
        // - promedioTotalNacidosPorParto = totalCriasNacidas / totalPartos
        BigDecimal porcentajeEfectividadInseminacion = BigDecimal.ZERO;
        BigDecimal porcentajeSupervivencia = BigDecimal.ZERO;
        BigDecimal porcentajeMortalidad = BigDecimal.ZERO;
        BigDecimal promedioTotalNacidosPorParto = BigDecimal.ZERO;

        BigDecimal promedioVivos = totalPartos > 0
                ? BigDecimal.valueOf(totalVivos).divide(BigDecimal.valueOf(totalPartos), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal promedioBajas = totalPartos > 0
                ? BigDecimal.valueOf(totalBajas).divide(BigDecimal.valueOf(totalPartos), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal sumaPesos = partos.stream()
                .map(p -> p.getPesoPromedioNacimiento() != null ? p.getPesoPromedioNacimiento() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal pesoPromedioGeneral = totalPartos > 0
                ? sumaPesos.divide(BigDecimal.valueOf(totalPartos), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<EstadisticaCerdaDTO.ItemInseminacionDTO> listaIns = inseminaciones.stream()
                .map(ins -> {
                    String resultado;
                    if (Boolean.FALSE.equals(ins.getExitoso())) {
                        resultado = "❌ Falló Recelo (Repitió calor)";
                    } else {
                        boolean tienePartoPosterior = partos.stream()
                                .anyMatch(p -> !p.getFechaPartoReal().isBefore(ins.getFechaInseminacion()));
                        resultado = tienePartoPosterior ? "✅ Parió" : "⏳ En curso";
                    }
                    return new EstadisticaCerdaDTO.ItemInseminacionDTO(
                            ins.getFechaInseminacion(),
                            ins.getHorario(),
                            ins.getEncargado(),
                            ins.getTipoSemen(),
                            ins.getFechaPartoEstimado(),
                            resultado
                    );
                })
                .toList();

        List<EstadisticaCerdaDTO.ItemPartoDTO> listaPartos = partos.stream()
                .map(p -> new EstadisticaCerdaDTO.ItemPartoDTO(
                        p.getFechaPartoReal(),
                        p.getNacidosVivos(),
                        p.getNacidosMuertos(),
                        p.getSacrificados(),
                        p.getMomias(),
                        p.getPesoPromedioNacimiento() != null ? p.getPesoPromedioNacimiento() : BigDecimal.ZERO,
                        p.getObservaciones() != null ? p.getObservaciones() : "-"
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
                porcentajeEfectividadInseminacion,
                porcentajeSupervivencia,
                porcentajeMortalidad,
                promedioTotalNacidosPorParto,
                promedioVivos,
                promedioBajas,
                pesoPromedioGeneral,
                listaIns,
                listaPartos
        );
    }

    @Transactional(readOnly = true)
    public EstadisticaBandaDTO obtenerEstadisticasBanda(Long bandaId) {
        Banda banda = bandaRepository.findById(bandaId)
                .orElseThrow(() -> new ResourceNotFoundException("Banda no encontrada: " + bandaId));

        List<Cerda> cerdasBanda = cerdaRepository.findAll().stream()
                .filter(c -> c.getBanda() != null && c.getBanda().getId().equals(bandaId))
                .toList();

        List<LoteLechones> lotesBanda = loteLechonesRepository.findAll().stream()
                .filter(l -> l.getBanda() != null && l.getBanda().getId().equals(bandaId))
                .toList();

        List<Parto> partosBanda = partoRepository.findAll().stream()
                .filter(p -> p.getBanda() != null && p.getBanda().getId().equals(bandaId))
                .sorted(Comparator.comparing(Parto::getFechaPartoReal).reversed())
                .toList();

        int totalCerdosActivos = lotesBanda.stream().mapToInt(LoteLechones::getCantidadCerdosActual).sum();
        int totalVivosBanda = partosBanda.stream().mapToInt(Parto::getNacidosVivos).sum();
        int totalBajasBanda = partosBanda.stream()
                .mapToInt(p -> p.getNacidosMuertos() + p.getSacrificados() + p.getMomias())
                .sum();

        BigDecimal gastoTotalBanda = lotesBanda.stream()
                .map(l -> l.getCostoTotalLote() != null ? l.getCostoTotalLote() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal costoPromedioCerdo = totalCerdosActivos > 0
                ? gastoTotalBanda.divide(BigDecimal.valueOf(totalCerdosActivos), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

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

        List<EstadisticaBandaDTO.ResumenCerdaBandaDTO> resumenCerdas = cerdasBanda.stream()
                .map(c -> {
                    List<Parto> partosDeElla = partosBanda.stream()
                            .filter(p -> p.getCerda().getId().equals(c.getId()))
                            .toList();
                    int vivos = partosDeElla.stream().mapToInt(Parto::getNacidosVivos).sum();
                    int bajas = partosDeElla.stream()
                            .mapToInt(p -> p.getNacidosMuertos() + p.getSacrificados() + p.getMomias())
                            .sum();
                    return new EstadisticaBandaDTO.ResumenCerdaBandaDTO(
                            c.getSerial(),
                            c.getEstado().name(),
                            c.getUbicacion(),
                            c.getCalidad() != null ? c.getCalidad() : "BUENA",
                            partosDeElla.size(),
                            vivos,
                            bajas
                    );
                })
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
                costoPromedioCerdo,
                resumenLotes,
                resumenCerdas
        );
    }

    @Transactional
    public void actualizarCalidadCerda(String serial, String calidad, String motivo) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));
        cerda.setCalidad(calidad.trim().toUpperCase());
        cerda.setMotivoBajaCalidad(motivo != null ? motivo.trim() : null);
        cerdaRepository.save(cerda);
    }
}