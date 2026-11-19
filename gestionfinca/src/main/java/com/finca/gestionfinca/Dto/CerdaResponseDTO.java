package com.finca.gestionfinca.Dto;

import com.finca.gestionfinca.Model.EstadoCerda;
import java.time.LocalDate;

public record CerdaResponseDTO(
        Long id,
        String serial,
        String ubicacion,
        EstadoCerda estado,
        String calidad,
        String motivoBajaCalidad,
        Long bandaId,
        String nombreBanda,
        LocalDate fechaInicioProducto,
        LocalDate fechaInicioCalor,
        Integer recelosValidados
) {}