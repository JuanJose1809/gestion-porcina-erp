package com.finca.gestionfinca.Config;

import com.finca.gestionfinca.Service.CerdaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Borra definitivamente las cerdas que llevan 15 días o más en la papelera.
 *
 * Corre cada hora y también cada vez que arranca la aplicación, porque en hostings gratuitos
 * el servidor se "duerme" cuando nadie lo usa y una tarea a una hora fija podría no ejecutarse nunca.
 * Es el ÚNICO lugar que borra definitivamente por vencimiento (así no chocan dos borrados a la vez).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PapeleraScheduler {

    private final CerdaService cerdaService;

    @Scheduled(cron = "0 0 * * * *")
    public void limpiezaCadaHora() {
        ejecutar();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void limpiezaAlArrancar() {
        ejecutar();
    }

    private void ejecutar() {
        try {
            cerdaService.purgarPapeleraVencida();
        } catch (Exception e) {
            log.error("No se pudo limpiar la papelera: {}", e.getMessage(), e);
        }
    }
}
