package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PartoResponseDTO(
        Long id,
        String serialCerda,
        Long bandaId,
        String nombreBanda,
        LocalDate fechaPartoReal,
        Integer nacidosVivos,
        Integer nacidosMuertos,
        Integer sacrificados,
        Integer momias,
        Integer totalNacidosCamada, // Campo calculado en el servicio
        BigDecimal pesoPromedioNacimiento,
        String observaciones,
        LocalDate fechaVacunaParvo,
        LocalDate fechaVacunaVirvaguet,
        LocalDate fechaDesteteEstimado
) {}