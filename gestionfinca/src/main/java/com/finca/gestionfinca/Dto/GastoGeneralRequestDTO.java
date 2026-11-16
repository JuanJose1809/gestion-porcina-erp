package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public record GastoGeneralRequestDTO(
        String serialComprobante,

        @NotBlank(message = "La descripción del gasto es obligatoria")
        String descripcion,

        @NotNull(message = "El valor del gasto es obligatorio")
        @DecimalMin(value = "0.01", message = "El valor debe ser mayor a cero")
        BigDecimal valor,

        @NotNull(message = "La fecha del gasto es obligatoria")
        LocalDate fechaGasto
) {}