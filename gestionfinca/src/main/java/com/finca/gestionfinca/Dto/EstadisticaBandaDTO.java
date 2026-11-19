package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;
import java.util.List;

public record EstadisticaBandaDTO(
        Long bandaId,
        String nombreBanda,
        int totalCerdasEnBanda,
        int totalLotesEnBanda,
        int totalCerdosActivosEnLotes,
        int totalNacidosVivosBanda,
        int totalBajasBanda,
        BigDecimal gastoTotalBanda,
        BigDecimal costoPromedioPorCerdo,
        List<ResumenLoteDTO> lotes,
        List<ResumenCerdaBandaDTO> cerdas
) {
    public record ResumenLoteDTO(
            Long loteId,
            String serialLote,
            String corralUbicacion,
            int cantidadCerdosActual,
            BigDecimal costoTotalLote,
            BigDecimal costoPorCerdo
    ) {}

    public record ResumenCerdaBandaDTO(
            String serial,
            String estado,
            String ubicacion,
            String calidad,
            int partosEnBanda,
            int nacidosVivos,
            int totalBajas
    ) {}
}