package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "cerda")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Cerda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "serial", nullable = false, length = 50, unique = true)
    private String serial;

    @Column(name = "ubicacion", nullable = false, length = 50)
    private String ubicacion;

    @Column(name = "estado", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    private EstadoCerda estado;

    @Column(name = "calidad", length = 20)
    private String calidad;

    @Column(name = "motivo_baja_calidad")
    private String motivoBajaCalidad;

    @ManyToOne
    @JoinColumn(name = "banda_id")
    private Banda banda;

    @Column(name = "fecha_inicio_producto")
    private LocalDate fechaInicioProducto;

    @Column(name = "fecha_inicio_calor")
    private LocalDate fechaInicioCalor;
}