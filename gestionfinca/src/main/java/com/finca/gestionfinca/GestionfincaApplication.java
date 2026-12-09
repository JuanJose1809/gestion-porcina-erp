package com.finca.gestionfinca;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling // necesario para la limpieza automática de la papelera
public class GestionfincaApplication {

	public static void main(String[] args) {
		// Los servidores en la nube suelen estar en UTC: después de las 7 p. m. en Colombia ya sería "mañana".
		TimeZone.setDefault(TimeZone.getTimeZone("America/Bogota"));
		SpringApplication.run(GestionfincaApplication.class, args);
	}

}
