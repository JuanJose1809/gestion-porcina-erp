package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PartoRequestDTO(
        @NotBlank(message = "El serial de la cerda es obligatorio")
        String serialCerda,

        @NotNull(message = "El ID de la banda es obligatorio")
        Long bandaId,

        @NotNull(message = "La fecha real del parto es obligatoria")
        LocalDate fechaPartoReal,

        Integer nacidosVivos,
        Integer nacidosMuertos,
        Integer sacrificados,
        Integer momias,
        BigDecimal pesoPromedioNacimiento,
        String observaciones,
        List<CriaPartoDTO> crias
) {
        public record CriaPartoDTO(
                String genero,
                String estadoNacimiento,
                BigDecimal peso
        ) {}
}