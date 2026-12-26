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
        LocalDate fechaFinProducto,
        LocalDate fechaInicioCalor,
        Integer recelosValidados,
        LocalDate fechaUltimaInseminacion,  // null si no está inseminada/en gestación
        LocalDate fechaPartoEstimado,       // inseminación + 114 días
        LocalDate fechaEliminacion,         // solo para cerdas en la papelera
        Integer partosPrevios,              // los que tenía antes de entrar al sistema
        Integer totalPartos,                // previos + registrados
        LocalDate fechaBorradoDefinitivo    // fechaEliminacion + 15 días
) {}
