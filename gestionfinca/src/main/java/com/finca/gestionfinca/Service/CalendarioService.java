package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.CalendarioEventoDTO;
import com.finca.gestionfinca.Model.Inseminacion;
import com.finca.gestionfinca.Repository.InseminacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CalendarioService {

    private final InseminacionRepository inseminacionRepository;

    @Transactional(readOnly = true)
    public List<CalendarioEventoDTO> obtenerEventosCalendario(List<Long> bandaIds) {
        List<Inseminacion> inseminaciones = inseminacionRepository.findAll();
        List<CalendarioEventoDTO> eventos = new ArrayList<>();

        Set<Long> filtroBandas = (bandaIds != null && !bandaIds.isEmpty())
                ? Set.copyOf(bandaIds)
                : null;

        for (Inseminacion ins : inseminaciones) {
            Long bandaId = ins.getCerda().getBanda().getId();

            if (filtroBandas != null && !filtroBandas.contains(bandaId)) {
                continue;
            }

            String nombreBanda = ins.getCerda().getBanda().getNombreBanda();
            String serial = ins.getCerda().getSerial();

            agregarEvento(eventos, ins.getFechaRecelo1(), "RECELO_1", "Recelo 1 (Día 19)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaRecelo2(), "RECELO_2", "Recelo 2 (Día 39)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaVacunaGlasser(), "VACUNA_GLASSER", "Vacuna Glasser (Día 80)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaAumentoConcentrado(), "AUMENTO_CONCENTRADO", "Aumento Concentrado (Día 98)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaVacunaEcoli(), "VACUNA_ECOLI", "Vacuna E. coli (Día 100)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaPurga(), "PURGA", "Purga (Día 107)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaTrasladoParideras(), "TRASLADO_PARIDERA", "Traslado a Parideras (Día 110)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaPartoEstimado(), "PARTO_ESTIMADO", "Parto Estimado (Día 114)", bandaId, nombreBanda, serial);
        }

        eventos.sort(Comparator.comparing(CalendarioEventoDTO::fecha));
        return eventos;
    }

    private void agregarEvento(List<CalendarioEventoDTO> lista, LocalDate fecha, String tipo, String desc, Long bandaId, String nombreBanda, String serial) {
        if (fecha != null) {
            lista.add(new CalendarioEventoDTO(fecha, tipo, desc + " - Cerda " + serial, bandaId, nombreBanda, serial));
        }
    }
}