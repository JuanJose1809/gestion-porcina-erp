package com.finca.gestionfinca;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication

public class GestionfincaApplication {

	public static void main(String[] args) {
		SpringApplication.run(GestionfincaApplication.class, args);
	}

}
