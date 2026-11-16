package com.finca.gestionfinca.Dto;

import java.time.LocalDate;

public record CalendarioEventoDTO(
        LocalDate fecha,
        String tipoEvento,      // Ej: "RECELO_1", "VACUNA_GLASSER", "PARTO_ESTIMADO"
        String descripcion,     // Ej: "Recelo 1 - Cerda MARRANA-042"
        Long bandaId,
        String nombreBanda,
        String serialCerda
) {}