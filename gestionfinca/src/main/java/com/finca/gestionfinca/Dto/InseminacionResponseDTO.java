package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InseminacionResponseDTO(
        Long id,
        String serialCerda,
        LocalDate fechaInseminacion,
        String horario,
        String encargado,
        String tipoSemen,
        Integer numeroCiclo,
        BigDecimal costoInseminacion,

        // Fechas automáticas del ciclo biológico
        LocalDate fechaRecelo1,
        LocalDate fechaRecelo2,
        LocalDate fechaVacunaGlasser,
        LocalDate fechaAumentoConcentrado,
        LocalDate fechaVacunaEcoli,
        LocalDate fechaPurga,
        LocalDate fechaTrasladoParideras,
        LocalDate fechaPartoEstimado
) {}