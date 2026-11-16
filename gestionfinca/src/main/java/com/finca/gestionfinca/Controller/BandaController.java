package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.BandaRequestDTO;
import com.finca.gestionfinca.Dto.BandaResponseDTO;
import com.finca.gestionfinca.Service.BandaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bandas")
@RequiredArgsConstructor
public class BandaController {

    private final BandaService bandaService;

    @PostMapping
    public ResponseEntity<BandaResponseDTO> registrarBanda(@Valid @RequestBody BandaRequestDTO request) {
        BandaResponseDTO nuevaBanda = bandaService.registrarBanda(request);
        return new ResponseEntity<>(nuevaBanda, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<BandaResponseDTO>> obtenerTodas() {
        List<BandaResponseDTO> bandas = bandaService.obtenerTodas();
        return ResponseEntity.ok(bandas);
    }

    @GetMapping("/{id}")
    public ResponseEntity<BandaResponseDTO> obtenerPorId(@PathVariable Long id) {
        BandaResponseDTO banda = bandaService.obtenerPorId(id);
        return ResponseEntity.ok(banda);
    }
}