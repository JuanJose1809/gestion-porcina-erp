// LechonRequestDTO.java
package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record LechonRequestDTO(
        @NotBlank(message = "El género es obligatorio (MACHO/HEMBRA)")
        String genero,
        @NotNull(message = "El peso inicial es obligatorio")
        BigDecimal pesoActual
) {}