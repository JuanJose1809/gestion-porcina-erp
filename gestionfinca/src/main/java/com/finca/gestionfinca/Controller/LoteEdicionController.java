package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.EditarLechonesRequestDTO;
import com.finca.gestionfinca.Dto.LechonResponseDTO;
import com.finca.gestionfinca.Service.LechonService;
import com.finca.gestionfinca.Service.LoteEdicionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Editar los cerdos de un lote y mandarlo a la papelera. */
@RestController
@RequestMapping("/api/lotes/{id}")
@RequiredArgsConstructor
public class LoteEdicionController {

    private final LoteEdicionService edicionService;
    private final LechonService lechonService;

    /** Todos los cerdos del lote, también los muertos. */
    @GetMapping("/edicion")
    public ResponseEntity<List<LechonResponseDTO>> listar(@PathVariable Long id) {
        return ResponseEntity.ok(lechonService.todosLosDelLote(id));
    }

    @PutMapping("/edicion")
    public ResponseEntity<Void> editar(@PathVariable Long id, @Valid @RequestBody EditarLechonesRequestDTO request) {
        edicionService.editarLechones(id, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> enviarAPapelera(@PathVariable Long id) {
        edicionService.enviarAPapelera(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/restaurar")
    public ResponseEntity<Void> restaurar(@PathVariable Long id) {
        edicionService.restaurar(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/definitivo")
    public ResponseEntity<Void> eliminarDefinitivamente(@PathVariable Long id) {
        edicionService.eliminarDefinitivamente(id);
        return ResponseEntity.noContent().build();
    }
}
