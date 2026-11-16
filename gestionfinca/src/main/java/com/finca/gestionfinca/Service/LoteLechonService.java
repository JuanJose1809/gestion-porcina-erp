package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.LechonRequestDTO;
import com.finca.gestionfinca.Dto.LoteLechonRequestDTO;
import com.finca.gestionfinca.Dto.LoteLechonResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.Banda;
import com.finca.gestionfinca.Model.Lechon;
import com.finca.gestionfinca.Model.LoteLechones;
import com.finca.gestionfinca.Model.Parto;
import com.finca.gestionfinca.Repository.BandaRepository;
import com.finca.gestionfinca.Repository.LechonRepository;
import com.finca.gestionfinca.Repository.LoteLechonesRepository;
import com.finca.gestionfinca.Repository.PartoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoteLechonService {

    private final LoteLechonesRepository loteRepository;
    private final LechonRepository lechonRepository;
    private final BandaRepository bandaRepository;
    private final PartoRepository partoRepository;

    @Transactional
    public LoteLechonResponseDTO crearLoteConLechones(LoteLechonRequestDTO request) {
        log.info("Creando lote {} para la banda ID: {}", request.serialLote(), request.bandaId());

        Banda banda = bandaRepository.findById(request.bandaId())
                .orElseThrow(() -> new ResourceNotFoundException("Banda no encontrada: " + request.bandaId()));

        Parto parto = null;
        if (request.partoId() != null) {
            parto = partoRepository.findById(request.partoId())
                    .orElseThrow(() -> new ResourceNotFoundException("Parto no encontrado: " + request.partoId()));
        }

        // 1. Guardar cabecera del lote
        LoteLechones lote = new LoteLechones();
        lote.setBanda(banda);
        lote.setSerialLote(request.serialLote());
        lote.setCorralUbicacion(request.corralUbicacion());
        lote.setCantidadCerdosActual(request.lechones().size());
        LoteLechones loteGuardado = loteRepository.save(lote);

        // 2. Bloque 1: Procesamiento O(n) de la camada y acumulación de peso
        List<Lechon> listaLechones = new ArrayList<>();
        BigDecimal sumaPesos = BigDecimal.ZERO;

        for (LechonRequestDTO dto : request.lechones()) {
            Lechon lechon = new Lechon();
            lechon.setLote(loteGuardado);
            lechon.setParto(parto);
            lechon.setGenero(dto.genero().toUpperCase());
            lechon.setPesoActual(dto.pesoActual());
            lechon.setEstado("VIVO");

            listaLechones.add(lechon);
            sumaPesos = sumaPesos.add(dto.pesoActual());
        }

        lechonRepository.saveAll(listaLechones);

        // 3. Bloque 2: Cálculo de peso promedio del lote
        BigDecimal pesoPromedio = BigDecimal.ZERO;
        if (!listaLechones.isEmpty()) {
            pesoPromedio = sumaPesos.divide(BigDecimal.valueOf(listaLechones.size()), 2, RoundingMode.HALF_UP);
        }

        log.info("Lote {} creado con {} lechones. Peso promedio: {} kg",
                loteGuardado.getSerialLote(), listaLechones.size(), pesoPromedio);

        return new LoteLechonResponseDTO(
                loteGuardado.getId(),
                loteGuardado.getSerialLote(),
                loteGuardado.getCorralUbicacion(),
                banda.getId(),
                banda.getNombreBanda(),
                loteGuardado.getCantidadCerdosActual(),
                loteGuardado.getCostoTotalLote(),
                loteGuardado.getCostoPorCerdo(),
                pesoPromedio
        );
    }

    @Transactional
    public LoteLechonResponseDTO registrarMortalidadLechon(Long lechonId, String tipoMuerte) {
        Lechon lechon = lechonRepository.findById(lechonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lechón no encontrado: " + lechonId));

        if (!"VIVO".equals(lechon.getEstado())) {
            throw new IllegalStateException("El lechón ya no está activo (Estado actual: " + lechon.getEstado() + ")");
        }

        // Actualizar estado del lechón (ej. MUERTO_PRE_DESTETE o MUERTO_POST_DESTETE)
        lechon.setEstado(tipoMuerte);
        lechonRepository.save(lechon);

        LoteLechones lote = lechon.getLote();

        // 4. Bloque 3: Recálculo financiero por mortalidad
        int nuevaCantidad = Math.max(0, lote.getCantidadCerdosActual() - 1);
        lote.setCantidadCerdosActual(nuevaCantidad);

        if (nuevaCantidad > 0) {
            BigDecimal nuevoCostoIndividual = lote.getCostoTotalLote()
                    .divide(BigDecimal.valueOf(nuevaCantidad), 2, RoundingMode.HALF_UP);
            lote.setCostoPorCerdo(nuevoCostoIndividual);
        } else {
            lote.setCostoPorCerdo(BigDecimal.ZERO);
        }

        LoteLechones loteActualizado = loteRepository.save(lote);
        log.warn("Mortalidad registrada ({}). Lote {} ahora tiene {} cerdos. Nuevo costo/cerdo: {}",
                tipoMuerte, loteActualizado.getSerialLote(), loteActualizado.getCantidadCerdosActual(), loteActualizado.getCostoPorCerdo());

        return new LoteLechonResponseDTO(
                loteActualizado.getId(),
                loteActualizado.getSerialLote(),
                loteActualizado.getCorralUbicacion(),
                loteActualizado.getBanda().getId(),
                loteActualizado.getBanda().getNombreBanda(),
                loteActualizado.getCantidadCerdosActual(),
                loteActualizado.getCostoTotalLote(),
                loteActualizado.getCostoPorCerdo(),
                BigDecimal.ZERO
        );
    }
}