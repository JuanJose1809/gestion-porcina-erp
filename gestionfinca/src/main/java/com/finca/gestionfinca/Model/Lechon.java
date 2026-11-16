package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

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

    @Column(name = "peso_actual", nullable = false, precision = 5, scale = 2)
    private BigDecimal pesoActual;

    @Column(nullable = false, length = 30)
    private String estado = "VIVO"; // VIVO, MUERTO_PRE_DESTETE, MUERTO_POST_DESTETE, VENDIDO
}