package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;

public record SimulacionConsumoResponseDTO(
        String nombreProducto,
        BigDecimal stockActual,
        BigDecimal cantidadRequerida,
        boolean stockSuficiente,
        BigDecimal faltante,
        BigDecimal costoTotalEstimado
) {}