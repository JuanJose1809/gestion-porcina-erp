package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.EdicionCerdaDTO;
import com.finca.gestionfinca.Dto.EditarCerdaRequestDTO;
import com.finca.gestionfinca.Dto.EditarDesteteRequestDTO;
import com.finca.gestionfinca.Dto.EditarInseminacionRequestDTO;
import com.finca.gestionfinca.Dto.EditarPartoRequestDTO;
import com.finca.gestionfinca.Service.EdicionCerdaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Pantalla "Editar cerda". Todas las respuestas devuelven la cerda completa ya actualizada. */
@RestController
@RequestMapping("/api/cerdas/{serial}/edicion")
@RequiredArgsConstructor
public class EdicionCerdaController {

    private final EdicionCerdaService edicionService;

    @GetMapping
    public ResponseEntity<EdicionCerdaDTO> obtener(@PathVariable String serial) {
        return ResponseEntity.ok(edicionService.obtener(serial));
    }

    @PutMapping
    public ResponseEntity<EdicionCerdaDTO> editarDatos(
            @PathVariable String serial, @Valid @RequestBody EditarCerdaRequestDTO request) {
        return ResponseEntity.ok(edicionService.editarDatos(serial, request));
    }

    @PostMapping("/inseminaciones")
    public ResponseEntity<EdicionCerdaDTO> agregarInseminacion(
            @PathVariable String serial, @Valid @RequestBody EditarInseminacionRequestDTO request) {
        return ResponseEntity.ok(edicionService.agregarInseminacion(serial, request));
    }

    @PutMapping("/inseminaciones/{id}")
    public ResponseEntity<EdicionCerdaDTO> editarInseminacion(
            @PathVariable String serial, @PathVariable Long id, @Valid @RequestBody EditarInseminacionRequestDTO request) {
        return ResponseEntity.ok(edicionService.editarInseminacion(serial, id, request));
    }

    @DeleteMapping("/inseminaciones/{id}")
    public ResponseEntity<EdicionCerdaDTO> eliminarInseminacion(@PathVariable String serial, @PathVariable Long id) {
        return ResponseEntity.ok(edicionService.eliminarInseminacion(serial, id));
    }

    @PostMapping("/partos")
    public ResponseEntity<EdicionCerdaDTO> agregarParto(
            @PathVariable String serial, @Valid @RequestBody EditarPartoRequestDTO request) {
        return ResponseEntity.ok(edicionService.agregarParto(serial, request));
    }

    @PutMapping("/partos/{id}")
    public ResponseEntity<EdicionCerdaDTO> editarParto(
            @PathVariable String serial, @PathVariable Long id, @Valid @RequestBody EditarPartoRequestDTO request) {
        return ResponseEntity.ok(edicionService.editarParto(serial, id, request));
    }

    @PutMapping("/destetes/{id}")
    public ResponseEntity<EdicionCerdaDTO> editarDestete(
            @PathVariable String serial, @PathVariable Long id, @Valid @RequestBody EditarDesteteRequestDTO request) {
        return ResponseEntity.ok(edicionService.editarDestete(serial, id, request));
    }

    @DeleteMapping("/destetes/{id}")
    public ResponseEntity<EdicionCerdaDTO> eliminarDestete(@PathVariable String serial, @PathVariable Long id) {
        return ResponseEntity.ok(edicionService.eliminarDestete(serial, id));
    }

    @DeleteMapping("/partos/{id}")
    public ResponseEntity<EdicionCerdaDTO> eliminarParto(@PathVariable String serial, @PathVariable Long id) {
        return ResponseEntity.ok(edicionService.eliminarParto(serial, id));
    }
}
