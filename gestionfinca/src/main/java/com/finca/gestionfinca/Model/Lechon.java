package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "lechon")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Lechon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lote_id", nullable = false)
    private LoteLechones lote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parto_id")
    private Parto parto;

    @Column(nullable = false, length = 10)
    private String genero; // MACHO, HEMBRA

    @Column(name = "peso_actual", nullable = false, precision = 8, scale = 2)
    private BigDecimal pesoActual;

    @Column(nullable = false, length = 30)
    private String estado = "VIVO"; // VIVO, MUERTO, VENDIDO

    // Los dos pesajes, en gramos. null = no se pesó.
    @Column(name = "peso_nacimiento", precision = 8, scale = 2)
    private BigDecimal pesoNacimiento;

    @Column(name = "peso_destete", precision = 8, scale = 2)
    private BigDecimal pesoDestete;

    // La cerda que lo cría. Empieza siendo la que lo parió y cambia si se traslada.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerda_actual_id")
    private Cerda cerdaActual;

    // null = todavía no se ha destetado
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destete_id")
    private Destete destete;

    @Column(name = "causa_muerte", length = 20)
    @Enumerated(EnumType.STRING)
    private CausaMuerte causaMuerte;

    @Column(name = "fecha_muerte")
    private LocalDate fechaMuerte;
}