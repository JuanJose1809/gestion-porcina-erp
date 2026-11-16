package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.LoteLechonRequestDTO;
import com.finca.gestionfinca.Dto.LoteLechonResponseDTO;
import com.finca.gestionfinca.Service.LoteLechonService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lotes")
@RequiredArgsConstructor
public class LoteLechonController {

    private final LoteLechonService loteService;

    @PostMapping
    public ResponseEntity<LoteLechonResponseDTO> crearLote(@Valid @RequestBody LoteLechonRequestDTO request) {
        return new ResponseEntity<>(loteService.crearLoteConLechones(request), HttpStatus.CREATED);
    }

    @PutMapping("/lechones/{lechonId}/mortalidad")
    public ResponseEntity<LoteLechonResponseDTO> registrarMortalidad(
            @PathVariable Long lechonId,
            @RequestParam(defaultValue = "MUERTO_PRE_DESTETE") String tipoMuerte) {
        return ResponseEntity.ok(loteService.registrarMortalidadLechon(lechonId, tipoMuerte));
    }
}