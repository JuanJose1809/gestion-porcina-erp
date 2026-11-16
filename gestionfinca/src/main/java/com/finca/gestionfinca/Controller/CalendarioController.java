package com.finca.gestionfinca.Controler;

import com.finca.gestionfinca.Dto.CalendarioEventoDTO;
import com.finca.gestionfinca.Service.CalendarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/calendario")
@RequiredArgsConstructor
public class CalendarioController {

    private final CalendarioService calendarioService;

    // Ejemplo de llamada: GET /api/calendario  o  GET /api/calendario?bandas=1,2
    @GetMapping
    public ResponseEntity<List<CalendarioEventoDTO>> obtenerCalendario(
            @RequestParam(required = false) List<Long> bandas
    ) {
        return ResponseEntity.ok(calendarioService.obtenerEventosCalendario(bandas));
    }
}