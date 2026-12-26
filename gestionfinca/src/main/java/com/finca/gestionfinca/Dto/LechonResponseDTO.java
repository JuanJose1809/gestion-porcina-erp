package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;

public record LechonResponseDTO(
        Long id,
        int numero,           // posición dentro de su camada de nacimiento
        String genero,
        String serialMadre,   // la que lo parió
        String serialActual,  // la que lo está criando o lo destetó
        BigDecimal pesoNacimiento,
        BigDecimal pesoDestete,
        boolean destetado,
        String estado // VIVO, la causa de la muerte, o SIN_CAUSA
) {}
