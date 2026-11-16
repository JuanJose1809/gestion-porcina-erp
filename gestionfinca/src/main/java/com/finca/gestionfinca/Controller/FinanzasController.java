// FinanzasController.java
package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.GastoGeneralRequestDTO;
import com.finca.gestionfinca.Model.GastoGeneral;
import com.finca.gestionfinca.Service.GastoGeneralService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/gastos")
@RequiredArgsConstructor
public class FinanzasController {

    private final GastoGeneralService gastoService;

    @PostMapping
    public ResponseEntity<GastoGeneral> registrar(@Valid @RequestBody GastoGeneralRequestDTO request) {
        return new ResponseEntity<>(gastoService.registrarGasto(request), HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<GastoGeneral> modificar(@PathVariable Long id, @Valid @RequestBody GastoGeneralRequestDTO request) {
        return ResponseEntity.ok(gastoService.modificarGasto(id, request));
    }

    @GetMapping("/filtrar")
    public ResponseEntity<List<GastoGeneral>> filtrarPorMes(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return ResponseEntity.ok(gastoService.filtrarPorFechas(inicio, fin));
    }
}