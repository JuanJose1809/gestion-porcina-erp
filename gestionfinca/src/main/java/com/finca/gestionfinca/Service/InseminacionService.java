package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.InseminacionRequestDTO;
import com.finca.gestionfinca.Dto.InseminacionResponseDTO;
import com.finca.gestionfinca.Model.Cerda;
import com.finca.gestionfinca.Model.EstadoCerda;
import com.finca.gestionfinca.Model.Inseminacion;
import com.finca.gestionfinca.Repository.CerdaRepository;
import com.finca.gestionfinca.Repository.InseminacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class InseminacionService {

    /** Estados desde los que se puede inseminar. */
    private static final Set<EstadoCerda> ESTADOS_INSEMINABLES = Set.of(EstadoCerda.EN_CALOR, EstadoCerda.VACIA);

    private final InseminacionRepository inseminacionRepository;
    private final CerdaRepository cerdaRepository;
    private final CerdaService cerdaService;

    @Transactional
    public InseminacionResponseDTO registrarInseminacion(InseminacionRequestDTO request) {
        Cerda cerda = cerdaService.buscarActiva(request.serialCerda());

        // Antes se podía inseminar una cerda en gestación o lactancia por error.
        if (!ESTADOS_INSEMINABLES.contains(cerda.getEstado())) {
            throw new IllegalStateException("No se puede inseminar la cerda " + cerda.getSerial()
                    + " porque está en estado " + cerda.getEstado() + ". Debe estar EN CALOR o VACÍA.");
        }

        if (cerda.getBanda() == null) {
            throw new IllegalStateException("La cerda no tiene banda. Pásala a una banda antes de inseminarla.");
        }

        List<Inseminacion> historial = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial());
        if (!historial.isEmpty() && request.fechaInseminacion().isBefore(historial.get(0).getFechaInseminacion())) {
            throw new IllegalArgumentException("La fecha de inseminación no puede ser anterior a la última registrada: "
                    + historial.get(0).getFechaInseminacion() + ".");
        }

        cerda.setEstado(EstadoCerda.INSEMINADA);
        cerdaRepository.save(cerda);

        Inseminacion inseminacion = new Inseminacion();
        inseminacion.setFechaInseminacion(request.fechaInseminacion());
        inseminacion.setHorario(request.horario().trim().toUpperCase());
        inseminacion.setEncargado(request.encargado().trim());
        inseminacion.setTipoSemen(request.tipoSemen().trim());
        inseminacion.setCostoInseminacion(request.costoInseminacion());
        inseminacion.setObservaciones(request.observaciones() != null && !request.observaciones().isBlank()
                ? request.observaciones().trim() : null);
        inseminacion.setNumeroCiclo(historial.size() + 1);
        inseminacion.setRecelosValidados(0);
        inseminacion.setCerda(cerda);

        return mapearADTO(inseminacionRepository.save(inseminacion));
    }

    @Transactional(readOnly = true)
    public List<InseminacionResponseDTO> obtenerHistorialPorCerda(String serial) {
        return inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(serial.trim().toUpperCase())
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
                i.getCostoInseminacion(),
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
