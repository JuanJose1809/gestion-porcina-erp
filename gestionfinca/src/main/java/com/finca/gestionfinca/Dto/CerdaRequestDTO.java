package com.finca.gestionfinca.Dto;

import com.finca.gestionfinca.Model.EstadoCerda;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CerdaRequestDTO(
        @NotBlank(message = "El serial de la cerda no puede estar vacío")
        @Pattern(regexp = "^[A-Za-z0-9 _-]{1,50}$",
                message = "El serial solo puede tener letras, números, espacios, guiones y guion bajo, máximo 50")
        String serial,
        String ubicacion,
        @NotNull(message = "El estado de la cerda es obligatorio")
        EstadoCerda estado,
        String calidad,
        String motivoBajaCalidad,
        @NotNull(message = "El ID de la banda es obligatorio")
        Long bandaId // <--- Assegura't que es diu 'bandaId'
) {}