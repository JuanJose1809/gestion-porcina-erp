package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.InseminacionRequestDTO;
import com.finca.gestionfinca.Dto.InseminacionResponseDTO;
import com.finca.gestionfinca.Service.InseminacionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inseminaciones")
@RequiredArgsConstructor
public class InseminacionController {

    private final InseminacionService inseminacionService;

    @PostMapping
    public ResponseEntity<InseminacionResponseDTO> registrar(@Valid @RequestBody InseminacionRequestDTO request) {
        InseminacionResponseDTO dto = inseminacionService.registrarInseminacion(request);
        return new ResponseEntity<>(dto, HttpStatus.CREATED);
    }

    @GetMapping("/cerda/{serial}")
    public ResponseEntity<List<InseminacionResponseDTO>> obtenerHistorial(@PathVariable String serial) {
        List<InseminacionResponseDTO> historial = inseminacionService.obtenerHistorialPorCerda(serial);
        return ResponseEntity.ok(historial);
    }
}