package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EditarPartoRequestDTO(
        @NotNull(message = "La fecha del parto es obligatoria")
        @PastOrPresent(message = "La fecha del parto no puede ser futura")
        LocalDate fechaPartoReal,
        @NotNull(message = "Indica cuántos nacieron vivos")
        @Min(value = 0, message = "Las cantidades no pueden ser negativas")
        @Max(value = 30, message = "Máximo 30 por cada cantidad")
        Integer nacidosVivos,
        @NotNull(message = "Indica cuántos nacieron muertos")
        @Min(value = 0, message = "Las cantidades no pueden ser negativas")
        @Max(value = 30, message = "Máximo 30 por cada cantidad")
        Integer nacidosMuertos,
        @NotNull(message = "Indica cuántos fueron sacrificados")
        @Min(value = 0, message = "Las cantidades no pueden ser negativas")
        @Max(value = 30, message = "Máximo 30 por cada cantidad")
        Integer sacrificados,
        @NotNull(message = "Indica cuántas momias hubo")
        @Min(value = 0, message = "Las cantidades no pueden ser negativas")
        @Max(value = 30, message = "Máximo 30 por cada cantidad")
        Integer momias,
        @DecimalMin(value = "0.0", message = "El peso no puede ser negativo")
        BigDecimal pesoPromedioNacimiento, // null = no se pesaron
        String observaciones,
        boolean dejarComoActual // solo al agregar: la cerda pasa a LACTANCIA y los vivos entran al lote
) {}
