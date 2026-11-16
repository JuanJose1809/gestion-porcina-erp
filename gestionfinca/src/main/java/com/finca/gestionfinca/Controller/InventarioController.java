// InventarioController.java
package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.ConsumoBandaRequestDTO;
import com.finca.gestionfinca.Dto.InventarioRequestDTO;
import com.finca.gestionfinca.Dto.SimulacionConsumoResponseDTO;
import com.finca.gestionfinca.Model.ConsumoBanda;
import com.finca.gestionfinca.Model.Inventario;
import com.finca.gestionfinca.Service.ConsumoBandaService;
import com.finca.gestionfinca.Service.InventarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/inventario")
@RequiredArgsConstructor
public class InventarioController {

    private final InventarioService inventarioService;
    private final ConsumoBandaService consumoBandaService;

    @PostMapping
    public ResponseEntity<Inventario> crearProducto(@Valid @RequestBody InventarioRequestDTO request) {
        return new ResponseEntity<>(inventarioService.crearOActualizarProducto(request), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<Inventario>> listarInventario() {
        return ResponseEntity.ok(inventarioService.listarTodo());
    }

    @PutMapping("/{id}/reabastecer")
    public ResponseEntity<Inventario> reabastecer(
            @PathVariable Long id,
            @RequestParam BigDecimal cantidad,
            @RequestParam(required = false) BigDecimal nuevoPrecio) {
        return ResponseEntity.ok(inventarioService.reabastecerStock(id, cantidad, nuevoPrecio));
    }

    @GetMapping("/simular-consumo")
    public ResponseEntity<SimulacionConsumoResponseDTO> simular(
            @RequestParam Long inventarioId,
            @RequestParam BigDecimal cantidadRequerida) {
        return ResponseEntity.ok(consumoBandaService.simularConsumo(inventarioId, cantidadRequerida));
    }

    @PostMapping("/consumir")
    public ResponseEntity<ConsumoBanda> consumirParaBanda(@Valid @RequestBody ConsumoBandaRequestDTO request) {
        return new ResponseEntity<>(consumoBandaService.registrarConsumoReal(request), HttpStatus.CREATED);
    }
}