package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.NotBlank;

public record BandaRequestDTO(
        @NotBlank(message = "El nombre de la banda no puede estar vacío")
        String nombreBanda
) {}