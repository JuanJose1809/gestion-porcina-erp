package com.finca.gestionfinca.Dto;

import com.finca.gestionfinca.Model.CausaMuerte;
import jakarta.validation.constraints.NotNull;

public record BajaLechonRequestDTO(
        Long lechonId, // solo puede faltar en lotes antiguos sin registro individual
        @NotNull(message = "Escoge la causa de la muerte")
        CausaMuerte causa
) {}
