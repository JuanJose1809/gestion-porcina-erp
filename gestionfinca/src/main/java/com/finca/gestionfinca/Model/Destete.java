package com.finca.gestionfinca.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Resultado de un destete: lo que la cerda DESTETÓ, que puede ser distinto de lo que parió
 * si le pasaron lechones de otra. Los totales se guardan calculados: son una foto del momento
 * y no cambian aunque después esos cerdos mueran o se muevan. Los pesos están en gramos.
 */
@Entity
@Table(name = "destete")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Destete {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerda_id", nullable = false)
    private Cerda cerda;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parto_id", nullable = false)
    private Parto parto;

    // Banda que tenía al destetar; al pasar a VACÍA la cerda queda sin banda.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "banda_id")
    private Banda banda;

    // Sin llave foránea a propósito: si el lote se borra, la estadística se conserva.
    @Column(name = "lote_id")
    private Long loteId;

    @Column(name = "serial_lote", length = 50)
    private String serialLote;

    @Column(name = "fecha_destete", nullable = false)
    private LocalDate fechaDestete;

    @Column(name = "dias_lactancia", nullable = false)
    private Integer diasLactancia;

    @Column(name = "total_destetados", nullable = false)
    private Integer totalDestetados;

    @Column(name = "peso_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal pesoTotal;

    @Column(name = "peso_promedio", precision = 10, scale = 2)
    private BigDecimal pesoPromedio;

    // Promedio por cerdo. null si ninguno se pesó al nacer.
    @Column(name = "ganancia_peso", precision = 10, scale = 2)
    private BigDecimal gananciaPeso;

    @Column(name = "ganancia_por_dia", precision = 10, scale = 2)
    private BigDecimal gananciaPorDia;

    @Column(columnDefinition = "TEXT")
    private String observaciones;
}
