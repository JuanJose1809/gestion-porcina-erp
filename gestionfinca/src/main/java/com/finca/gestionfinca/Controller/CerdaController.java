package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.CerdaRequestDTO;
import com.finca.gestionfinca.Dto.CerdaResponseDTO;
import com.finca.gestionfinca.Service.CerdaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/cerdas")
@RequiredArgsConstructor
public class CerdaController {

    private final CerdaService cerdaService;

    @GetMapping
    public ResponseEntity<List<CerdaResponseDTO>> obtenerTodas() {
        return ResponseEntity.ok(cerdaService.obtenerTodasLasCerdas());
    }

    @GetMapping("/{serial}")
    public ResponseEntity<CerdaResponseDTO> obtenerPorSerial(@PathVariable String serial) {
        return ResponseEntity.ok(cerdaService.obtenerPorSerial(serial));
    }

    @PostMapping
    public ResponseEntity<CerdaResponseDTO> registrarCerda(@Valid @RequestBody CerdaRequestDTO request) {
        return new ResponseEntity<>(cerdaService.registrarCerda(request), HttpStatus.CREATED);
    }

    @PutMapping("/{serial}")
    public ResponseEntity<CerdaResponseDTO> actualizarCerda(
            @PathVariable String serial,
            @Valid @RequestBody CerdaRequestDTO request) {
        return ResponseEntity.ok(cerdaService.actualizarCerda(serial, request));
    }

    @PutMapping("/{serial}/iniciar-producto")
    public ResponseEntity<CerdaResponseDTO> iniciarProducto(
            @PathVariable String serial,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.ok(cerdaService.iniciarProducto(serial, fecha));
    }

    @PutMapping("/{serial}/detener-producto")
    public ResponseEntity<CerdaResponseDTO> detenerProducto(
            @PathVariable String serial,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.ok(cerdaService.detenerProductoYEntrarEnCalor(serial, fecha));
    }

    @PutMapping("/{serial}/cancelar-calor")
    public ResponseEntity<CerdaResponseDTO> cancelarCalor(@PathVariable String serial) {
        return ResponseEntity.ok(cerdaService.cancelarCalorPorError(serial));
    }

    @PutMapping("/{serial}/recelo")
    public ResponseEntity<CerdaResponseDTO> registrarRecelo(
            @PathVariable String serial,
            @RequestParam boolean quedoPrenada,
            @RequestParam(required = false) Long nuevaBandaId) {
        return ResponseEntity.ok(cerdaService.registrarRecelo(serial, quedoPrenada, nuevaBandaId));
    }

    @PutMapping("/{serial}/trasladar")
    public ResponseEntity<CerdaResponseDTO> trasladarCerda(
            @PathVariable String serial,
            @RequestParam String nuevaUbicacion) {
        return ResponseEntity.ok(cerdaService.trasladarUbicacion(serial, nuevaUbicacion));
    }

    @PutMapping("/{serial}/cambiar-banda")
    public ResponseEntity<CerdaResponseDTO> cambiarBanda(
            @PathVariable String serial,
            @RequestParam Long nuevaBandaId) {
        return ResponseEntity.ok(cerdaService.cambiarBanda(serial, nuevaBandaId));
    }

    @PutMapping("/{serial}/destetar")
    public ResponseEntity<CerdaResponseDTO> destetarCerda(
            @PathVariable String serial,
            @RequestParam String nuevoCorral) {
        return ResponseEntity.ok(cerdaService.destetarCerda(serial, nuevoCorral));
    }

    @DeleteMapping("/{serial}")
    public ResponseEntity<Void> eliminarCerda(@PathVariable String serial) {
        cerdaService.eliminarCerda(serial);
        return ResponseEntity.noContent().build();
    }
}