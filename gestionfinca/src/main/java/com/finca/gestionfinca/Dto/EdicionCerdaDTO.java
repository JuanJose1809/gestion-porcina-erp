package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Todo lo que la pantalla "Editar cerda" necesita: sus datos, sus inseminaciones y sus partos. */
public record EdicionCerdaDTO(
        CerdaResponseDTO cerda,
        List<ItemInseminacion> inseminaciones,
        List<ItemParto> partos,
        List<DesteteResponseDTO> destetes
) {
    public record ItemInseminacion(
            Long id,
            LocalDate fechaInseminacion,
            String horario,
            String encargado,
            String tipoSemen,
            BigDecimal costoInseminacion,
            String observaciones,
            Boolean exitoso // null = en curso, true = quedó preñada, false = no quedó
    ) {}

    public record ItemParto(
            Long id,
            LocalDate fechaPartoReal,
            Integer nacidosVivos,
            Integer nacidosMuertos,
            Integer sacrificados,
            Integer momias,
            BigDecimal pesoPromedioNacimiento,
            String observaciones,
            String serialLote // null si sus lechones no están en ningún lote (parto antiguo)
    ) {}
}
