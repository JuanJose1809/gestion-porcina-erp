package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.BandaRequestDTO;
import com.finca.gestionfinca.Dto.BandaResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.Banda;
import com.finca.gestionfinca.Repository.BandaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BandaService {

    private final BandaRepository bandaRepository;

    public BandaResponseDTO registrarBanda(BandaRequestDTO request) {
        Banda banda = new Banda();
        banda.setNombreBanda(request.nombreBanda());

        Banda bandaGuardada = bandaRepository.save(banda);

        return new BandaResponseDTO(bandaGuardada.getId(), bandaGuardada.getNombreBanda());
    }

    public List<BandaResponseDTO> obtenerTodas() {
        return bandaRepository.findAll().stream()
                .map(banda -> new BandaResponseDTO(banda.getId(), banda.getNombreBanda()))
                .toList();
    }

    public BandaResponseDTO obtenerPorId(Long id) {
        Banda banda = bandaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + id));

        return new BandaResponseDTO(banda.getId(), banda.getNombreBanda());
    }
}