package com.finca.gestionfinca.Dto;

import com.finca.gestionfinca.Model.EstadoCerda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;

/**
 * Registro de una cerda nueva en el estado en que ya se encuentra.
 * Todo se guarda en UNA sola transacción: si algo falla, no queda nada a medias.
 */
public record RegistroCerdaCompletoDTO(
        @NotBlank(message = "El serial de la cerda no puede estar vacío")
        @Pattern(regexp = "^[A-Za-z0-9 _-]{1,50}$",
                message = "El serial solo puede tener letras, números, espacios, guiones y guion bajo, máximo 50")
        String serial,
        @NotBlank(message = "La ubicación es obligatoria")
        String ubicacion,
        Long bandaId, // solo puede faltar si la cerda está VACÍA
        @NotNull(message = "El estado actual de la cerda es obligatorio")
        EstadoCerda estadoActual,
        LocalDate fechaInicioProducto,   // CON_PRODUCTO
        LocalDate fechaFinProducto,      // CON_PRODUCTO
        @Min(value = 0, message = "La cantidad de partos no puede ser negativa")
        @Max(value = 30, message = "Revisa la cantidad de partos anteriores")
        Integer partosPrevios,
        LocalDate fechaInicioCalor,      // EN_CALOR
        @Valid InseminacionRequestDTO inseminacion, // INSEMINADA / GESTACION
        Integer recelosValidados,        // GESTACION (1 o 2)
        @Valid PartoRequestDTO parto     // LACTANCIA
) {}
