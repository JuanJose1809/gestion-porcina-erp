package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record InseminacionRequestDTO(
        @NotBlank(message = "El serial de la cerda es obligatorio")
        String serialCerda,

        @NotNull(message = "La fecha de inseminación es obligatoria")
        LocalDate fechaInseminacion,

        @NotBlank(message = "El horario es obligatorio (MAÑANA/TARDE)")
        String horario,

        @NotBlank(message = "El nombre del encargado es obligatorio")
        String encargado,

        @NotBlank(message = "El tipo de semen es obligatorio")
        String tipoSemen,

        @NotNull(message = "El número de ciclo es obligatorio")
        Integer numeroCiclo
) {}