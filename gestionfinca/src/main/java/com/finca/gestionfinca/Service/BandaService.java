package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.BandaResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.Banda;
import com.finca.gestionfinca.Repository.BandaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** Las bandas son fijas, de la 1 a la 5, y se reutilizan en cada ciclo. Nadie las crea a mano. */
@Service
@RequiredArgsConstructor
public class BandaService {

    public static final int TOTAL_BANDAS = 5;

    private final BandaRepository bandaRepository;

    /** Crea las que falten. Se llama al arrancar la aplicación. */
    @Transactional
    public void asegurarBandasFijas() {
        for (int i = 1; i <= TOTAL_BANDAS; i++) {
            if (bandaRepository.existsByNombreBandaIgnoreCase("Banda " + i)) continue;
            Banda banda = new Banda();
            banda.setNombreBanda("Banda " + i);
            banda.setFechaCreacion(LocalDate.now());
            banda.setCostoTotalAcumulado(BigDecimal.ZERO);
            banda.setEstado("ACTIVA");
            bandaRepository.save(banda);
        }
    }

    /** Solo las fijas. Una banda antigua, como la 6, sigue guardada pero ya no se puede escoger. */
    @Transactional(readOnly = true)
    public List<BandaResponseDTO> obtenerTodas() {
        return bandaRepository.findAll().stream()
                .filter(b -> b.getNombreBanda().matches("(?i)banda [1-" + TOTAL_BANDAS + "]"))
                .sorted(Comparator.comparing(b -> b.getNombreBanda().toLowerCase()))
                .map(b -> new BandaResponseDTO(b.getId(), b.getNombreBanda()))
                .toList();
    }

    @Transactional(readOnly = true)
    public BandaResponseDTO obtenerPorId(Long id) {
        Banda banda = bandaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + id));
        return new BandaResponseDTO(banda.getId(), banda.getNombreBanda());
    }
}
