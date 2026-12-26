package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "inseminaciones")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Inseminacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate fechaInseminacion;

    @Column(nullable = false)
    private String horario;

    @Column(nullable = false)
    private String encargado;

    @Column(nullable = false)
    private String tipoSemen;

    private Integer numeroCiclo;

    @Column(name = "costo_inseminacion", precision = 12, scale = 2)
    private BigDecimal costoInseminacion;

    @Column(name = "exitoso")
    private Boolean exitoso;

    @Column(name = "recelos_validados")
    private Integer recelosValidados = 0;

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerda_id", nullable = false)
    private Cerda cerda;

    public LocalDate getFechaRecelo1() {
        return fechaInseminacion.plusDays(19);
    }

    public LocalDate getFechaRecelo2() {
        return fechaInseminacion.plusDays(39);
    }

    public LocalDate getFechaVacunaGlasser() {
        return fechaInseminacion.plusDays(80);
    }

    public LocalDate getFechaAumentoConcentrado() {
        return fechaInseminacion.plusDays(98);
    }

    public LocalDate getFechaVacunaEcoli() {
        return fechaInseminacion.plusDays(100);
    }

    public LocalDate getFechaPurga() {
        return fechaInseminacion.plusDays(107);
    }

    public LocalDate getFechaTrasladoParideras() {
        return fechaInseminacion.plusDays(110);
    }

    public LocalDate getFechaPartoEstimado() {
        return fechaInseminacion.plusDays(114);
    }
}