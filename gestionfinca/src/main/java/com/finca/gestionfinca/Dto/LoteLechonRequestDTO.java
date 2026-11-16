// LoteLechonRequestDTO.java
package com.finca.gestionfinca.Dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record LoteLechonRequestDTO(
        @NotNull(message = "El ID de la banda es obligatorio")
        Long bandaId,
        Long partoId,
        @NotBlank(message = "El serial del lote es obligatorio")
        String serialLote,
        @NotBlank(message = "El corral es obligatorio")
        String corralUbicacion,
        @NotEmpty(message = "Debe enviar al menos un lechón")
        @Valid
        List<LechonRequestDTO> lechones
) {}