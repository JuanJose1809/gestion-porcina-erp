package com.finca.gestionfinca.Dto;

import com.finca.gestionfinca.Model.EstadoCerda;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CerdaRequestDTO(
        @NotBlank(message = "El serial de la cerda no puede estar vacío")
        String serial,
        String ubicacion,
        @NotNull(message = "El estado de la cerda es obligatorio")
        EstadoCerda estado,
        String calidad,
        String motivoBajaCalidad,
        @NotNull(message = "El ID de la banda es obligatorio")
        Long bandaId // <--- Assegura't que es diu 'bandaId'
) {}