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

    // Fecha en que se quita el producto. Es la planeada hasta que se quita de verdad.
    @Column(name = "fecha_fin_producto")
    private LocalDate fechaFinProducto;

    @Column(name = "fecha_inicio_calor")
    private LocalDate fechaInicioCalor;

    // Papelera: si tiene fecha, la cerda está "eliminada" y se borra de verdad a los 15 días.
    @Column(name = "fecha_eliminacion")
    private LocalDate fechaEliminacion;

    // Lechones que murieron por culpa de la madre (aplastados, mordidos...).
    @Column(name = "lechones_muertos_por_madre")
    private Integer lechonesMuertosPorMadre = 0;

    // Partos que ya tenía antes de registrarla en el sistema.
    @Column(name = "partos_previos")
    private Integer partosPrevios = 0;

    public boolean estaEnPapelera() {
        return fechaEliminacion != null;
    }
}