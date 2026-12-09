package com.finca.gestionfinca.Config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * El frontend lo sirve el mismo Spring Boot (misma dirección y puerto que la API),
 * así que ya no hace falta CORS. Antes estaba abierto a cualquier origen ("*").
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Entrar a la raíz del sitio abre directamente la aplicación.
        registry.addRedirectViewController("/", "/frontend/index.html");
    }
}
