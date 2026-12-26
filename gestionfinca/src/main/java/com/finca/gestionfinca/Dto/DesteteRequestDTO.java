package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DesteteRequestDTO(
        @NotNull(message = "La fecha del destete es obligatoria")
        @PastOrPresent(message = "La fecha del destete no puede ser futura")
        LocalDate fechaDestete,
        @NotBlank(message = "Indica la jaula a la que pasa la madre")
        String nuevaJaula,
        String observaciones,
        @NotNull(message = "Faltan los pesos de los cerdos")
        List<PesoLechonDTO> pesos
) {
    /** Peso en gramos. */
    public record PesoLechonDTO(Long lechonId, BigDecimal peso) {}
}
