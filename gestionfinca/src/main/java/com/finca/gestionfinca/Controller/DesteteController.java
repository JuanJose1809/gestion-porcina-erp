package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Dto.DesteteRequestDTO;
import com.finca.gestionfinca.Dto.DesteteResponseDTO;
import com.finca.gestionfinca.Dto.LechonResponseDTO;
import com.finca.gestionfinca.Service.DesteteService;
import com.finca.gestionfinca.Service.LechonService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cerdas/{serial}")
@RequiredArgsConstructor
public class DesteteController {

    private final DesteteService desteteService;
    private final LechonService lechonService;

    /** Los cerdos que hay que pesar al destetar. */
    @GetMapping("/lactantes")
    public ResponseEntity<List<LechonResponseDTO>> lactantes(@PathVariable String serial) {
        return ResponseEntity.ok(lechonService.enLactancia(serial));
    }

    @PostMapping("/destete")
    public ResponseEntity<DesteteResponseDTO> destetar(
            @PathVariable String serial, @Valid @RequestBody DesteteRequestDTO request) {
        return new ResponseEntity<>(desteteService.registrar(serial, request), HttpStatus.CREATED);
    }
}
