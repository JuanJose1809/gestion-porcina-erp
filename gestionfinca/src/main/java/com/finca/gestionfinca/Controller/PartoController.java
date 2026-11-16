package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.PartoRequestDTO;
import com.finca.gestionfinca.Dto.PartoResponseDTO;
import com.finca.gestionfinca.Service.PartoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/partos")
@RequiredArgsConstructor
public class PartoController {

    private final PartoService partoService;

    @PostMapping
    public ResponseEntity<PartoResponseDTO> registrarParto(@Valid @RequestBody PartoRequestDTO request) {
        PartoResponseDTO response = partoService.registrarParto(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/cerda/{serial}")
    public ResponseEntity<List<PartoResponseDTO>> obtenerPorCerda(@PathVariable String serial) {
        return ResponseEntity.ok(partoService.obtenerPartosPorCerda(serial));
    }
}