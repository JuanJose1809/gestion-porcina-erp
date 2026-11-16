package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record InventarioRequestDTO(
        @NotBlank(message = "El nombre del producto es obligatorio")
        String nombreProducto,

        @NotBlank(message = "El tipo de producto es obligatorio (CONCENTRADO, VACUNA, MEDICAMENTO, SEMEN)")
        String tipoProducto,

        @NotNull(message = "La cantidad inicial es obligatoria")
        @DecimalMin(value = "0.0", message = "La cantidad no puede ser negativa")
        BigDecimal cantidadDisponible,

        @NotBlank(message = "La unidad de medida es obligatoria (KG, BULTO, DOSIS, ML)")
        String unidadMedida,

        @NotNull(message = "El precio unitario es obligatorio")
        @DecimalMin(value = "0.01", message = "El precio debe ser mayor a cero")
        BigDecimal precioUnitario
) {}