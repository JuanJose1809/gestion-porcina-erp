package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    private String horario; // MAÑANA / TARDE

    @Column(nullable = false)
    private String encargado; // Trabajador responsable

    @Column(nullable = false)
    private String tipoSemen; // ej. 337 / Materno

    private Integer numeroCiclo; // Ciclo 1, 2, 3... de la cerda

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerda_id", nullable = false)
    private Cerda cerda;

    // Métodos de cálculo de fechas de la máquina de estados biológica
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