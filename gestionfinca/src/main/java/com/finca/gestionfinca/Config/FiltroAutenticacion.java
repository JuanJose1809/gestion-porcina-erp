package com.finca.gestionfinca.Config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Protege TODA la aplicación. Sin sesión iniciada:
 *  - las páginas redirigen a la pantalla de inicio de sesión (login.html);
 *  - la API responde 401 (el frontend entonces manda al login).
 *
 * Si APP_CLAVE no está configurada, la app NO queda abierta: responde 503.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class FiltroAutenticacion extends OncePerRequestFilter {

    public static final String PAGINA_LOGIN = "/frontend/login.html";

    // Lo único que se puede ver sin iniciar sesión
    private static final Set<String> RUTAS_PUBLICAS = Set.of(
            "/salud",
            PAGINA_LOGIN,
            "/api/auth/login",
            "/favicon.ico"
    );

    private final SesionService sesionService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String ruta = request.getRequestURI();

        // Ruta para que el hosting sepa que la app está viva.
        if ("/salud".equals(ruta)) {
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write("ok");
            return;
        }

        if (!sesionService.estaConfigurada()) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write("Falta configurar la variable de entorno APP_CLAVE.");
            return;
        }

        // Las páginas y los datos no se guardan en la caché del navegador: así, después de cerrar sesión,
        // el botón "atrás" o abrir la página de nuevo no muestra información vieja sin pedir la clave.
        if (!ruta.endsWith(".css") && !ruta.endsWith(".png") && !ruta.endsWith(".ico")) {
            response.setHeader("Cache-Control", "no-store");
        }

        if (RUTAS_PUBLICAS.contains(ruta) || sesionService.sesionValida(request)) {
            chain.doFilter(request, response);
            return;
        }

        if (ruta.startsWith("/api/")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"status\":401,\"message\":\"Tu sesión terminó. Inicia sesión de nuevo.\"}");
        } else {
            response.sendRedirect(PAGINA_LOGIN);
        }
    }
}
