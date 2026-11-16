package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;


@Entity
@Table(name = "banda")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
public class Banda {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre_banda", nullable = false, length = 50, unique = true)
    private String nombreBanda;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDate fechaCreacion;

    @Column(name = "costo_total_acumulado")
    private BigDecimal costoTotalAcumulado;

    @Column(name = "estado",  nullable = false, length = 30)
    private String estado;
}
