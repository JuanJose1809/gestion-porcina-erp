package com.finca.gestionfinca.Dto;

import com.finca.gestionfinca.Model.EstadoCerda;

public record CerdaResponseDTO (
        Long id,
        String serial,
        String ubicacion,
        EstadoCerda estado,
        String calidad,
        String motivoBajaCalidad,
        Long bandaId,
        String nombreBanda
){}
