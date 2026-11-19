package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.BandaResponseDTO;
import com.finca.gestionfinca.Service.BandaService;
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
    public ResponseEntity<BandaResponseDTO> registrarBanda() {
        return new ResponseEntity<>(bandaService.registrarSiguienteBanda(), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<BandaResponseDTO>> obtenerTodas() {
        return ResponseEntity.ok(bandaService.obtenerTodas());
    }

    @GetMapping("/{id}")
    public ResponseEntity<BandaResponseDTO> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(bandaService.obtenerPorId(id));
    }
}