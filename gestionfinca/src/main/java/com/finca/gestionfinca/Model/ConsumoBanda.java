package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "consumo_banda")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConsumoBanda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "banda_id", nullable = false)
    private Banda banda;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventario_id", nullable = false)
    private Inventario inventario;

    @Column(name = "cantidad_usada", nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidadUsada;

    @Column(name = "costo_unitario_momento", nullable = false, precision = 10, scale = 2)
    private BigDecimal costoUnitarioMomento;

    @Column(name = "costo_subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoSubtotal;

    @Column(name = "fecha_consumo", nullable = false)
    private LocalDateTime fechaConsumo;

    @Column(name = "descripcion_proceso", length = 100)
    private String descripcionProceso;
}