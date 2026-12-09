package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.BajaLechonRequestDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.LoteLechones;
import com.finca.gestionfinca.Repository.LechonRepository;
import com.finca.gestionfinca.Repository.LoteLechonesRepository;
import com.finca.gestionfinca.Service.CerdaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@RestController
@RequestMapping("/api/lotes")
@RequiredArgsConstructor
public class LoteLechonController {

    private final LoteLechonesRepository loteRepository;
    private final LechonRepository lechonRepository;
    private final CerdaService cerdaService;

    public record LoteDTO(
            Long id,
            String serialLote,
            String corralUbicacion,
            Long bandaId,
            String nombreBanda,
            Integer cantidadCerdosActual,
            BigDecimal costoTotalLote,
            BigDecimal costoPorCerdo,
            String estado
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<LoteDTO>> listarLotes() {
        return ResponseEntity.ok(loteRepository.findAll().stream().map(this::aDTO).toList());
    }

    @PutMapping("/{id}/asignar-corral")
    @Transactional
    public ResponseEntity<LoteDTO> asignarCorral(@PathVariable Long id, @RequestParam String corral) {
        if (corral == null || corral.isBlank()) {
            throw new IllegalArgumentException("Debe indicar el corral.");
        }
        LoteLechones lote = buscarLote(id);
        lote.setCorralUbicacion(CerdaService.normalizarUbicacion(corral));
        return ResponseEntity.ok(aDTO(loteRepository.save(lote)));
    }

    /**
     * Registra la muerte/baja de un cerdo del lote.
     * Si fue culpa de la madre (lo aplastó, lo mordió...), se le suma a sus estadísticas.
     * Antes el frontend enviaba esos datos pero el backend los ignoraba.
     */
    @PutMapping("/{id}/baja-cerdo")
    @Transactional
    public ResponseEntity<LoteDTO> registrarBajaCerdo(
            @PathVariable Long id,
            @RequestBody(required = false) BajaLechonRequestDTO baja) {
        LoteLechones lote = buscarLote(id);
        if (lote.getCantidadCerdosActual() <= 0) {
            throw new IllegalStateException("El lote ya no tiene cerdos activos.");
        }

        int nuevaCantidad = lote.getCantidadCerdosActual() - 1;
        lote.setCantidadCerdosActual(nuevaCantidad);
        lote.setCostoPorCerdo(nuevaCantidad > 0
                ? lote.getCostoTotalLote().divide(BigDecimal.valueOf(nuevaCantidad), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);

        // Mantener coherente el registro individual de lechones: uno vivo pasa a muerto.
        lechonRepository.findByLoteId(lote.getId()).stream()
                .filter(l -> "VIVO".equals(l.getEstado()))
                .findFirst()
                .ifPresent(l -> {
                    l.setEstado("MUERTO");
                    lechonRepository.save(l);
                });

        if (baja != null && Boolean.TRUE.equals(baja.culpaMadre())
                && baja.serialMadre() != null && !baja.serialMadre().isBlank()) {
            cerdaService.registrarLechonMuertoPorMadre(baja.serialMadre());
        }

        return ResponseEntity.ok(aDTO(loteRepository.save(lote)));
    }

    private LoteLechones buscarLote(Long id) {
        return loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado: " + id));
    }

    private LoteDTO aDTO(LoteLechones l) {
        return new LoteDTO(
                l.getId(),
                l.getSerialLote(),
                l.getCorralUbicacion(),
                l.getBanda().getId(),
                l.getBanda().getNombreBanda(),
                l.getCantidadCerdosActual(),
                l.getCostoTotalLote(),
                l.getCostoPorCerdo(),
                l.getEstado() != null ? l.getEstado() : "ABIERTO"
        );
    }
}
