package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PartoRequestDTO(
        @NotBlank(message = "El serial de la cerda es obligatorio")
        String serialCerda,

        @NotNull(message = "El ID de la banda es obligatorio")
        Long bandaId,

        @NotNull(message = "La fecha real del parto es obligatoria")
        LocalDate fechaPartoReal,

        @NotNull(message = "Nacidos vivos es obligatorio")
        @Min(value = 0, message = "No puede ser negativo")
        Integer nacidosVivos,

        @NotNull(message = "Nacidos muertos es obligatorio")
        @Min(value = 0, message = "No puede ser negativo")
        Integer nacidosMuertos,

        @NotNull(message = "Sacrificados es obligatorio")
        @Min(value = 0, message = "No puede ser negativo")
        Integer sacrificados,

        @NotNull(message = "Momias es obligatorio")
        @Min(value = 0, message = "No puede ser negativo")
        Integer momias,

        BigDecimal pesoPromedioNacimiento,

        String observaciones
) {}