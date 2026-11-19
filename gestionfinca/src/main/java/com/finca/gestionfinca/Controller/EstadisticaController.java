package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.EstadisticaBandaDTO;
import com.finca.gestionfinca.Dto.EstadisticaCerdaDTO;
import com.finca.gestionfinca.Dto.EstadisticaGeneralDTO;
import com.finca.gestionfinca.Service.EstadisticaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/estadisticas")
@RequiredArgsConstructor
public class EstadisticaController {

    private final EstadisticaService estadisticaService;

    @GetMapping("/general")
    public ResponseEntity<EstadisticaGeneralDTO> estadisticasGenerales() {
        return ResponseEntity.ok(estadisticaService.obtenerEstadisticasGenerales());
    }

    @GetMapping("/cerda/{serial}")
    public ResponseEntity<EstadisticaCerdaDTO> estadisticasPorCerda(@PathVariable String serial) {
        return ResponseEntity.ok(estadisticaService.obtenerEstadisticasCerda(serial));
    }

    @GetMapping("/banda/{bandaId}")
    public ResponseEntity<EstadisticaBandaDTO> estadisticasPorBanda(@PathVariable Long bandaId) {
        return ResponseEntity.ok(estadisticaService.obtenerEstadisticasBanda(bandaId));
    }

    @PutMapping("/cerda/{serial}/calidad")
    public ResponseEntity<Void> reportarCalidadCerda(
            @PathVariable String serial,
            @RequestParam String calidad,
            @RequestParam(required = false) String motivo) {
        estadisticaService.actualizarCalidadCerda(serial, calidad, motivo);
        return ResponseEntity.ok().build();
    }
}