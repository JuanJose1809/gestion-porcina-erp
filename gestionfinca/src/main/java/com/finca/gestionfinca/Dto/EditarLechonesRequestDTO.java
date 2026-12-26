package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

/** Correcciones a los cerdos de una cerda dentro de un lote. Se guardan todas o ninguna. */
public record EditarLechonesRequestDTO(
        @NotNull(message = "Faltan los cerdos que se van a corregir")
        List<LechonDTO> lechones,
        List<Long> eliminados // registrados por error: se quitan también del parto
) {
    public record LechonDTO(
            Long id,
            String genero,
            BigDecimal pesoNacimiento, // gramos, null = no se pesó
            BigDecimal pesoDestete,    // gramos, solo si ya se destetó
            String estado              // VIVO, una causa de muerte, o SIN_CAUSA en muertes antiguas
    ) {}
}
