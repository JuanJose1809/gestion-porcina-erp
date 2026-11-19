package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.LoteLechones;
import com.finca.gestionfinca.Repository.LoteLechonesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@RestController
@RequestMapping("/api/lotes")
@RequiredArgsConstructor
public class LoteLechonController {

    private final LoteLechonesRepository loteRepository;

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
    public ResponseEntity<List<LoteDTO>> listarLotes() {
        List<LoteDTO> lista = loteRepository.findAll().stream()
                .map(l -> new LoteDTO(
                        l.getId(),
                        l.getSerialLote(),
                        l.getCorralUbicacion(),
                        l.getBanda().getId(),
                        l.getBanda().getNombreBanda(),
                        l.getCantidadCerdosActual(),
                        l.getCostoTotalLote(),
                        l.getCostoPorCerdo(),
                        l.getEstado() != null ? l.getEstado() : "ABIERTO"
                ))
                .toList();
        return ResponseEntity.ok(lista);
    }

    @PutMapping("/{id}/asignar-corral")
    public ResponseEntity<LoteDTO> asignarCorral(@PathVariable Long id, @RequestParam String corral) {
        LoteLechones lote = loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado: " + id));
        lote.setCorralUbicacion(corral.trim().toUpperCase());
        LoteLechones guardado = loteRepository.save(lote);
        return ResponseEntity.ok(new LoteDTO(
                guardado.getId(), guardado.getSerialLote(), guardado.getCorralUbicacion(),
                guardado.getBanda().getId(), guardado.getBanda().getNombreBanda(),
                guardado.getCantidadCerdosActual(), guardado.getCostoTotalLote(),
                guardado.getCostoPorCerdo(), guardado.getEstado()
        ));
    }

    @PutMapping("/{id}/baja-cerdo")
    public ResponseEntity<LoteDTO> registrarBajaCerdo(@PathVariable Long id) {
        LoteLechones lote = loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado: " + id));

        if (lote.getCantidadCerdosActual() <= 0) {
            throw new IllegalStateException("El lote ya no tiene cerdos activos.");
        }

        int nuevaCantidad = lote.getCantidadCerdosActual() - 1;
        lote.setCantidadCerdosActual(nuevaCantidad);

        if (nuevaCantidad > 0) {
            lote.setCostoPorCerdo(lote.getCostoTotalLote().divide(BigDecimal.valueOf(nuevaCantidad), 2, RoundingMode.HALF_UP));
        } else {
            lote.setCostoPorCerdo(BigDecimal.ZERO);
        }

        LoteLechones actualizado = loteRepository.save(lote);
        return ResponseEntity.ok(new LoteDTO(
                actualizado.getId(), actualizado.getSerialLote(), actualizado.getCorralUbicacion(),
                actualizado.getBanda().getId(), actualizado.getBanda().getNombreBanda(),
                actualizado.getCantidadCerdosActual(), actualizado.getCostoTotalLote(),
                actualizado.getCostoPorCerdo(), actualizado.getEstado()
        ));
    }
}