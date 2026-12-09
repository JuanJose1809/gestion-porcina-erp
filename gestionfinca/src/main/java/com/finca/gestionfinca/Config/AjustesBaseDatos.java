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
