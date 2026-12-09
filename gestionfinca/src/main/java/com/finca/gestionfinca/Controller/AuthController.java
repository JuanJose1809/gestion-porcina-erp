package com.finca.gestionfinca.Controller;

import com.finca.gestionfinca.Config.SesionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final SesionService sesionService;

    public record LoginRequest(String usuario, String clave) {}

    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> login(@RequestBody LoginRequest req,
                                                     HttpServletRequest request,
                                                     HttpServletResponse response) {
        String error = sesionService.iniciarSesion(req.usuario(), req.clave(), request.getRemoteAddr(), response);
        if (error != null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", error));
        }
        return ResponseEntity.ok(Map.of("usuario", sesionService.getUsuario()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse response) {
        sesionService.cerrarSesion(response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/yo")
    public ResponseEntity<Map<String, String>> quienSoy() {
        return ResponseEntity.ok(Map.of("usuario", sesionService.getUsuario()));
    }
}
