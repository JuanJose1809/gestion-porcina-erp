package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

public record EditarDesteteRequestDTO(
        @NotNull(message = "La fecha del destete es obligatoria")
        @PastOrPresent(message = "La fecha del destete no puede ser futura")
        LocalDate fechaDestete,
        String observaciones
) {}
