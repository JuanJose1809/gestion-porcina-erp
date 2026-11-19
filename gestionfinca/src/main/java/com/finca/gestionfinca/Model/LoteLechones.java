package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "lote_lechones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoteLechones {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "banda_id", nullable = false)
    private Banda banda;

    @Column(name = "serial_lote", nullable = false, unique = true, length = 50)
    private String serialLote;

    @Column(name = "corral_ubicacion", nullable = false, length = 50)
    private String corralUbicacion;

    @Column(name = "cantidad_cerdos_actual", nullable = false)
    private Integer cantidadCerdosActual = 0;

    @Column(name = "costo_total_lote", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoTotalLote = BigDecimal.ZERO;

    @Column(name = "costo_por_cerdo", nullable = false, precision = 10, scale = 2)
    private BigDecimal costoPorCerdo = BigDecimal.ZERO;

    @Column(name = "estado", length = 20)
    private String estado = "ABIERTO";
}