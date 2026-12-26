package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Pesos en gramos. */
public record DesteteResponseDTO(
        Long id,
        String serialCerda,
        String serialLote,
        LocalDate fechaDestete,
        Integer diasLactancia,
        Integer totalDestetados,
        BigDecimal pesoTotal,
        BigDecimal pesoPromedio,
        BigDecimal gananciaPeso,
        BigDecimal gananciaPorDia,
        String observaciones
) {}
