package com.finca.gestionfinca.Dto;

import java.math.BigDecimal;
import java.util.List;

public record EstadisticaGeneralDTO(
        int totalCerdas,
        int totalBandas,
        int totalLotesActivos,
        int totalLechonesVivosEnLotes,
        int totalPartosHistoricos,
        int totalNacidosVivosHistoricos,
        int totalBajasHistoricas,
        BigDecimal inversionTotalLotes,
        BigDecimal costoPromedioGlobalPorCerdo,
        List<EstadisticaBandaDTO> resumenPorBandas,
        List<EstadisticaBandaDTO.ResumenCerdaBandaDTO> resumenTodasLasCerdas
) {}