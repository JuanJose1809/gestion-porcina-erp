package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ConsumoBandaRequestDTO(
        @NotNull(message = "El ID de la banda es obligatorio")
        Long bandaId,

        @NotNull(message = "El ID del producto en inventario es obligatorio")
        Long inventarioId,

        @NotNull(message = "La cantidad a usar es obligatoria")
        @DecimalMin(value = "0.01", message = "La cantidad usada debe ser mayor a cero")
        BigDecimal cantidadUsada,

        Long loteId, // opcional: si viene, todo el costo va a ese lote

        String descripcionProceso // Ej: "Vacuna Parvo Día 12" o "Dosis Fluchin Día 5"
) {}