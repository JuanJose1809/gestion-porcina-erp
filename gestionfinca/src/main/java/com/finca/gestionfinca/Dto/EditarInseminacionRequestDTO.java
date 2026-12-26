package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EditarInseminacionRequestDTO(
        @NotNull(message = "La fecha de inseminación es obligatoria")
        @PastOrPresent(message = "La fecha de inseminación no puede ser futura")
        LocalDate fechaInseminacion,
        @NotBlank(message = "El horario es obligatorio: MAÑANA o TARDE")
        String horario,
        @NotBlank(message = "El nombre del encargado es obligatorio")
        String encargado,
        @NotBlank(message = "El tipo de semen es obligatorio")
        String tipoSemen,
        @DecimalMin(value = "0.0", message = "El costo de inseminación no puede ser negativo")
        BigDecimal costoInseminacion,
        String observaciones,
        Boolean exitoso,         // null = en curso
        boolean dejarComoActual  // solo al agregar: la cerda pasa a INSEMINADA
) {}
