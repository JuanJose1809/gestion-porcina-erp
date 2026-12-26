package com.finca.gestionfinca.Config;

import com.finca.gestionfinca.Service.BandaService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Deja creadas las bandas 1 a 5 al arrancar. */
@Component
@RequiredArgsConstructor
public class BandasFijasInicial implements ApplicationRunner {

    private final BandaService bandaService;

    @Override
    public void run(ApplicationArguments args) {
        bandaService.asegurarBandasFijas();
    }
}
