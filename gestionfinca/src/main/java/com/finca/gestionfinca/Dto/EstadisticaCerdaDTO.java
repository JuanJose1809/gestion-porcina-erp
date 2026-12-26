package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record EstadisticaCerdaDTO(
        String serial,
        String nombreBanda,
        String ubicacion,
        String estado,
        String calidad,
        String motivoBajaCalidad,
        // Cantidades
        int totalInseminaciones,
        int inseminacionesExitosas,
        int inseminacionesFallidas,
        int totalPartos,
        int totalCriasNacidas,
        int totalNacidosVivos,
        int totalBajas,
        int totalNacidosMuertos,
        int totalSacrificados,
        int totalMomias,
        int lechonesMuertosPorMadre,
        // Porcentajes
        BigDecimal porcentajeEfectividadInseminacion,
        BigDecimal porcentajeSupervivencia,
        BigDecimal porcentajeMortalidad,
        // Promedios
        BigDecimal promedioTotalNacidosPorParto,
        BigDecimal promedioVivosPorParto,
        BigDecimal promedioBajasPorParto,
        BigDecimal pesoPromedioGeneral,
        BigDecimal promedioMuertosPorMadrePorParto,
        // Historiales
        List<ItemInseminacionDTO> historialInseminaciones,
        List<ItemPartoDTO> historialPartos,
        int partosPrevios,
        Map<String, Integer> muertesPorCausa,
        List<DesteteResponseDTO> historialDestetes
) {
    public record ItemInseminacionDTO(
            LocalDate fechaInseminacion,
            String horario,
            String encargado,
            String tipoSemen,
            BigDecimal costoInseminacion,
            String observaciones,
            LocalDate fechaPartoEstimado,
            String estadoResultado
    ) {}

    public record ItemPartoDTO(
            LocalDate fechaPartoReal,
            int nacidosVivos,
            int nacidosMuertos,
            int sacrificados,
            int momias,
            BigDecimal pesoPromedioNacimiento,
            String observaciones
    ) {}
}