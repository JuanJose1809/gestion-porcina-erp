package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.InseminacionRequestDTO;
import com.finca.gestionfinca.Dto.InseminacionResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.Cerda;
import com.finca.gestionfinca.Model.EstadoCerda;
import com.finca.gestionfinca.Model.Inseminacion;
import com.finca.gestionfinca.Repository.CerdaRepository;
import com.finca.gestionfinca.Repository.InseminacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InseminacionService {

    private final InseminacionRepository inseminacionRepository;
    private final CerdaRepository cerdaRepository;

    @Transactional
    public InseminacionResponseDTO registrarInseminacion(InseminacionRequestDTO request) {
        // 1. Buscar la cerda por su serial
        Cerda cerda = cerdaRepository.findBySerial(request.serialCerda())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + request.serialCerda()));

        // 2. Actualizar la máquina de estados de la cerda
        cerda.setEstado(EstadoCerda.INSEMINADA);
        cerdaRepository.save(cerda);

        // 3. Crear y mapear la nueva Inseminacion
        Inseminacion inseminacion = new Inseminacion();
        inseminacion.setFechaInseminacion(request.fechaInseminacion());
        inseminacion.setHorario(request.horario());
        inseminacion.setEncargado(request.encargado());
        inseminacion.setTipoSemen(request.tipoSemen());
        int cicloCalculado = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial()).size() + 1;
        inseminacion.setNumeroCiclo(cicloCalculado);        inseminacion.setCerda(cerda);

        Inseminacion guardada = inseminacionRepository.save(inseminacion);

        return mapearADTO(guardada);
    }

    @Transactional(readOnly = true)
    public List<InseminacionResponseDTO> obtenerHistorialPorCerda(String serial) {
        return inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(serial)
                .stream()
                .map(this::mapearADTO)
                .toList();
    }

    private InseminacionResponseDTO mapearADTO(Inseminacion i) {
        return new InseminacionResponseDTO(
                i.getId(),
                i.getCerda().getSerial(),
                i.getFechaInseminacion(),
                i.getHorario(),
                i.getEncargado(),
                i.getTipoSemen(),
                i.getNumeroCiclo(),
                i.getFechaRecelo1(),
                i.getFechaRecelo2(),
                i.getFechaVacunaGlasser(),
                i.getFechaAumentoConcentrado(),
                i.getFechaVacunaEcoli(),
                i.getFechaPurga(),
                i.getFechaTrasladoParideras(),
                i.getFechaPartoEstimado()
        );
    }
}