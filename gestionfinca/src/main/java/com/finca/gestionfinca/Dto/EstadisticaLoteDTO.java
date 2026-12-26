package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Pesos en gramos. */
public record EstadisticaLoteDTO(
        Long loteId,
        String serialLote,
        String nombreBanda,
        String ubicacion,
        String estado,
        int cerdosVivos,
        BigDecimal costoTotal,
        BigDecimal costoPorCerdo,
        PesajeDTO nacimiento,
        PesajeDTO destete,
        Map<String, Integer> muertesPorCausa,
        List<MadreDTO> madres,
        List<DesteteResponseDTO> destetes
) {
    public record PesajeDTO(int pesados, BigDecimal pesoTotal, BigDecimal pesoPromedio) {}

    public record MadreDTO(String serial, int nacidosVivos, int muertos) {}
}
