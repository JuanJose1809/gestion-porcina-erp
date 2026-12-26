package com.finca.gestionfinca.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record TrasladoLechonesRequestDTO(
        @NotNull(message = "Escoge los cerdos que se van a trasladar")
        List<Long> lechonIds,
        @NotBlank(message = "Escoge la cerda que los recibe")
        String serialDestino
) {}
