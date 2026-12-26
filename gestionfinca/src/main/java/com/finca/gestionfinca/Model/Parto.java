package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "parto")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Parto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerda_id", nullable = false)
    private Cerda cerda;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "banda_id") // vacía si es un parto antiguo de una cerda sin banda
    private Banda banda;

    @Column(name = "fecha_parto_real", nullable = false)
    private LocalDate fechaPartoReal;

    @Column(name = "nacidos_vivos", nullable = false)
    private Integer nacidosVivos;

    @Column(name = "nacidos_muertos", nullable = false)
    private Integer nacidosMuertos;

    @Column(nullable = false)
    private Integer sacrificados;

    @Column(nullable = false)
    private Integer momias;

    @Column(name = "peso_promedio_nacimiento", precision = 8, scale = 2)
    private BigDecimal pesoPromedioNacimiento;

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    // --- Cálculos Biológicos de Lactancia (T0 = fechaPartoReal) ---

    public LocalDate getFechaVacunaParvo() {
        return fechaPartoReal != null ? fechaPartoReal.plusDays(12) : null;
    }

    public LocalDate getFechaVacunaVirvaguet() {
        return fechaPartoReal != null ? fechaPartoReal.plusDays(19) : null;
    }

    public LocalDate getFechaDesteteEstimado() {
        return fechaPartoReal != null ? fechaPartoReal.plusDays(21) : null;
    }
}