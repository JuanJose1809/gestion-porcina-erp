// LoteLechonResponseDTO.java
package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;

public record LoteLechonResponseDTO(
        Long id,
        String serialLote,
        String corralUbicacion,
        Long bandaId,
        String nombreBanda,
        Integer cantidadCerdosActual,
        BigDecimal costoTotalLote,
        BigDecimal costoPorCerdo,
        BigDecimal pesoPromedioLote
) {}