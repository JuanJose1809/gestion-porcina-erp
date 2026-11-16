package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.CerdaRequestDTO;
import com.finca.gestionfinca.Dto.CerdaResponseDTO;
import com.finca.gestionfinca.Service.CerdaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;

@RestController
@RequestMapping("/api/cerdas")
@RequiredArgsConstructor
public class CerdaController {

    private final CerdaService cerdaService;


    @GetMapping
    public ResponseEntity<List<CerdaResponseDTO>> obtenerTodas() {
        List<CerdaResponseDTO> cerdas = cerdaService.obtenerTodasLasCerdas();
        return ResponseEntity.ok(cerdas);
    }

    @GetMapping("/{serial}")
    public ResponseEntity<CerdaResponseDTO> obtenerPorSerial(@PathVariable String serial) {
        CerdaResponseDTO cerda = cerdaService.obtenerPorSerial(serial);
        return ResponseEntity.ok(cerda);
    }

    @PostMapping
    public ResponseEntity<CerdaResponseDTO> registrarCerda(@Valid @RequestBody CerdaRequestDTO request) {
        CerdaResponseDTO nuevaCerda = cerdaService.registrarCerda(request);
        return new ResponseEntity<>(nuevaCerda, HttpStatus.CREATED);
    }

    @PutMapping("/{serial}")
    public ResponseEntity<CerdaResponseDTO> actualizarCerda(
            @PathVariable String serial,
            @Valid @RequestBody CerdaRequestDTO request
    ) {
        CerdaResponseDTO cerdaActualizada = cerdaService.actualizarCerda(serial, request);
        return ResponseEntity.ok(cerdaActualizada);
    }

    @DeleteMapping("/{serial}")
    public ResponseEntity<Void> eliminarCerda(@PathVariable String serial) {
        cerdaService.eliminarCerda(serial);
        return ResponseEntity.noContent().build(); // Retorna 204 NO_CONTENT
    }
}