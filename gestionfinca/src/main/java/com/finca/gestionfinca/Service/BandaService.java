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
import java.util.List;

@Service
@RequiredArgsConstructor
public class BandaService {

    private final BandaRepository bandaRepository;

    @Transactional
    public BandaResponseDTO registrarSiguienteBanda() {
        int maxNumero = bandaRepository.findAll().stream()
                .map(Banda::getNombreBanda)
                .filter(nombre -> nombre != null && nombre.toLowerCase().startsWith("banda "))
                .map(nombre -> nombre.substring(6).trim())
                .filter(numStr -> numStr.matches("\\d+"))
                .mapToInt(Integer::parseInt)
                .max()
                .orElse(0);

        int siguiente = maxNumero + 1;
        while (bandaRepository.existsByNombreBandaIgnoreCase("Banda " + siguiente)) {
            siguiente++;
        }

        Banda banda = new Banda();
        banda.setNombreBanda("Banda " + siguiente);
        banda.setFechaCreacion(LocalDate.now());
        banda.setCostoTotalAcumulado(BigDecimal.ZERO);
        banda.setEstado("ACTIVA");

        Banda guardada = bandaRepository.save(banda);
        return new BandaResponseDTO(guardada.getId(), guardada.getNombreBanda());
    }

    @Transactional(readOnly = true)
    public List<BandaResponseDTO> obtenerTodas() {
        return bandaRepository.findAll().stream()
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