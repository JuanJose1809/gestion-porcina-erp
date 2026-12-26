package com.finca.gestionfinca.Config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Cambios de columnas que Hibernate (ddl-auto=update) no hace por sí solo.
 *
 * Hibernate sabe AGREGAR columnas nuevas, pero no AMPLIAR las existentes.
 * Los pesos se guardan en gramos y la columna original era numeric(5,2) (máximo 999.99),
 * así que un lechón de 1.000 g o más hacía fallar el registro del parto.
 * Ampliar a numeric(8,2) no borra ni cambia datos y se puede ejecutar muchas veces sin problema.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class AjustesBaseDatos implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    private static final List<String> AJUSTES = List.of(
            "ALTER TABLE lechon ALTER COLUMN peso_actual TYPE numeric(8,2)",
            "ALTER TABLE parto ALTER COLUMN peso_promedio_nacimiento TYPE numeric(8,2)",
            // El peso es opcional (0 = sin pesar) y el sexo puede ser SIN_DATO. Si las tablas originales
            // tenían un CHECK que lo impedía, se quita; si no existe, no pasa nada.
            "ALTER TABLE lechon DROP CONSTRAINT IF EXISTS lechon_peso_actual_check",
            "ALTER TABLE lechon DROP CONSTRAINT IF EXISTS lechon_genero_check",
            "ALTER TABLE parto DROP CONSTRAINT IF EXISTS parto_peso_promedio_nacimiento_check",
            // Una cerda VACÍA puede estar sin banda.
            "ALTER TABLE cerda ALTER COLUMN banda_id DROP NOT NULL",
            "ALTER TABLE parto ALTER COLUMN banda_id DROP NOT NULL",
            // Los corrales ahora se llaman jaulas.
            "UPDATE cerda SET ubicacion = REPLACE(ubicacion, 'CORRAL', 'JAULA') WHERE ubicacion LIKE 'CORRAL%'",
            "UPDATE lote_lechones SET corral_ubicacion = REPLACE(corral_ubicacion, 'CORRAL', 'JAULA') WHERE corral_ubicacion LIKE 'CORRAL%'",
            // Textos guardados sin paréntesis.
            "UPDATE lote_lechones SET corral_ubicacion = REPLACE(REPLACE(corral_ubicacion, '(', ''), ')', '') WHERE corral_ubicacion LIKE '%(%'",
            "UPDATE cerda SET motivo_baja_calidad = REPLACE(motivo_baja_calidad, ' (muertos + sacrificados)', '') WHERE motivo_baja_calidad LIKE '%(muertos + sacrificados)'",
            // Lechones que ya existían: el peso que tenían es el de nacimiento y los cría la que los parió.
            // peso_actual = 1 era el valor de relleno cuando no se pesaban.
            "UPDATE lechon SET peso_nacimiento = peso_actual WHERE peso_nacimiento IS NULL AND peso_destete IS NULL AND peso_actual > 1",
            "UPDATE lechon SET cerda_actual_id = p.cerda_id FROM parto p WHERE lechon.parto_id = p.id AND lechon.cerda_actual_id IS NULL",
            "UPDATE cerda SET partos_previos = 0 WHERE partos_previos IS NULL",
            "UPDATE cerda SET lechones_muertos_por_madre = 0 WHERE lechones_muertos_por_madre IS NULL"
    );

    @Override
    public void run(ApplicationArguments args) {
        for (String sql : AJUSTES) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception e) {
                log.warn("Ajuste de base de datos no aplicado ({}): {}", sql, e.getMessage());
            }
        }
        log.info("Ajustes de base de datos verificados.");
    }
}
