package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.BajaLechonRequestDTO;
import com.finca.gestionfinca.Dto.EstadisticaLoteDTO;
import com.finca.gestionfinca.Dto.LechonResponseDTO;
import com.finca.gestionfinca.Dto.TrasladoLechonesRequestDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.LoteLechones;
import com.finca.gestionfinca.Repository.LoteLechonesRepository;
import com.finca.gestionfinca.Service.CerdaService;
import com.finca.gestionfinca.Service.EstadisticaService;
import com.finca.gestionfinca.Service.LechonService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/lotes")
@RequiredArgsConstructor
public class LoteLechonController {

    private final LoteLechonesRepository loteRepository;
    private final LechonService lechonService;
    private final EstadisticaService estadisticaService;

    public record LoteDTO(
            Long id,
            String serialLote,
            String ubicacion,
            Long bandaId,
            String nombreBanda,
            Integer cantidadCerdosActual,
            BigDecimal costoTotalLote,
            BigDecimal costoPorCerdo,
            String estado,
            EstadisticaLoteDTO.PesajeDTO nacimiento,
            EstadisticaLoteDTO.PesajeDTO destete,
            LocalDate fechaEliminacion
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<LoteDTO>> listarLotes() {
        return ResponseEntity.ok(loteRepository.findAll().stream()
                .filter(l -> !l.estaEnPapelera())
                .sorted(Comparator.comparing(LoteLechones::getId))
                .map(this::aDTO).toList());
    }

    @GetMapping("/papelera")
    @Transactional(readOnly = true)
    public ResponseEntity<List<LoteDTO>> listarPapelera() {
        return ResponseEntity.ok(loteRepository.findAll().stream()
                .filter(LoteLechones::estaEnPapelera).map(this::aDTO).toList());
    }

    @GetMapping("/{id}/lechones")
    public ResponseEntity<List<LechonResponseDTO>> listarLechones(@PathVariable Long id) {
        return ResponseEntity.ok(lechonService.vivosDelLote(id));
    }

    @PostMapping("/traslado-lechones")
    public ResponseEntity<Void> trasladarLechones(@Valid @RequestBody TrasladoLechonesRequestDTO request) {
        lechonService.trasladar(request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/asignar-corral")
    @Transactional
    public ResponseEntity<LoteDTO> asignarCorral(@PathVariable Long id, @RequestParam String corral) {
        if (corral == null || corral.isBlank()) {
            throw new IllegalArgumentException("Debe indicar la jaula.");
        }
        LoteLechones lote = loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado: " + id));
        lote.setCorralUbicacion(CerdaService.normalizarUbicacion(corral));
        return ResponseEntity.ok(aDTO(loteRepository.save(lote)));
    }

    /** Registra la muerte de un cerdo con su causa. Todas afectan a la madre, menos el accidente. */
    @PutMapping("/{id}/baja-cerdo")
    @Transactional
    public ResponseEntity<LoteDTO> registrarBajaCerdo(
            @PathVariable Long id, @Valid @RequestBody BajaLechonRequestDTO baja) {
        return ResponseEntity.ok(aDTO(lechonService.registrarBaja(id, baja)));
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
                l.getEstado() != null ? l.getEstado() : "ABIERTO",
                estadisticaService.pesajeNacimiento(l.getId()),
                estadisticaService.pesajeDestete(l.getId()),
                l.getFechaEliminacion()
        );
    }
}
