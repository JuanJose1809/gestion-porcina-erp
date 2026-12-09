package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.CalendarioEventoDTO;
import com.finca.gestionfinca.Model.EstadoCerda;
import com.finca.gestionfinca.Model.Inseminacion;
import com.finca.gestionfinca.Model.Parto;
import com.finca.gestionfinca.Repository.InseminacionRepository;
import com.finca.gestionfinca.Repository.PartoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CalendarioService {

    private final InseminacionRepository inseminacionRepository;
    private final PartoRepository partoRepository;

    @Transactional(readOnly = true)
    public List<CalendarioEventoDTO> obtenerEventosCalendario(List<Long> bandaIds) {
        List<Inseminacion> inseminaciones = inseminacionRepository.findAll();
        List<Parto> partos = partoRepository.findAll();
        List<CalendarioEventoDTO> eventos = new ArrayList<>();

        Set<Long> filtroBandas = (bandaIds != null && !bandaIds.isEmpty())
                ? Set.copyOf(bandaIds)
                : null;

        Map<Long, List<Inseminacion>> inseminacionesActivasPorBanda = new HashMap<>();

        for (Inseminacion ins : inseminaciones) {
            if (ins.getCerda() == null || ins.getCerda().getBanda() == null) continue;
            if (ins.getCerda().estaEnPapelera()) continue; // las cerdas en la papelera no salen en el calendario
            Long bandaId = ins.getCerda().getBanda().getId();

            if (filtroBandas != null && !filtroBandas.contains(bandaId)) continue;

            String nombreBanda = ins.getCerda().getBanda().getNombreBanda();
            String serial = ins.getCerda().getSerial();

            agregarEvento(eventos, ins.getFechaInseminacion(), "INSEMINACION", "Inseminación (" + ins.getHorario() + ")", bandaId, nombreBanda, serial);

            if (Boolean.FALSE.equals(ins.getExitoso())) {
                continue;
            }

            agregarEvento(eventos, ins.getFechaRecelo1(), "RECELO_1", "Recelo 1 (Día 19)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaRecelo2(), "RECELO_2", "Recelo 2 (Día 39)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaVacunaGlasser(), "VACUNA_GLASSER", "Vacuna Glasser (Día 80)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaAumentoConcentrado(), "AUMENTO_CONCENTRADO", "Aumento Concentrado (Día 98)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaVacunaEcoli(), "VACUNA_ECOLI", "Vacuna E. coli (Día 100)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaPurga(), "PURGA", "Purga (Día 107)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaTrasladoParideras(), "TRASLADO_PARIDERA", "Traslado a Parideras (Día 110)", bandaId, nombreBanda, serial);
            agregarEvento(eventos, ins.getFechaPartoEstimado(), "PARTO_ESTIMADO", "Parto Estimado (Día 114)", bandaId, nombreBanda, serial);

            EstadoCerda est = ins.getCerda().getEstado();
            if (est == EstadoCerda.INSEMINADA || est == EstadoCerda.RECELO || est == EstadoCerda.GESTACION) {
                inseminacionesActivasPorBanda.computeIfAbsent(bandaId, k -> new ArrayList<>()).add(ins);
            }
        }

        for (Map.Entry<Long, List<Inseminacion>> entry : inseminacionesActivasPorBanda.entrySet()) {
            Long bandaId = entry.getKey();
            List<Inseminacion> listaBanda = entry.getValue();
            if (listaBanda.isEmpty()) continue;

            Map<Long, LocalDate> ultimaFechaPorCerda = listaBanda.stream()
                    .collect(Collectors.toMap(
                            i -> i.getCerda().getId(),
                            Inseminacion::getFechaInseminacion,
                            (f1, f2) -> f1.isAfter(f2) ? f1 : f2
                    ));

            long promedioEpochDay = Math.round(
                    ultimaFechaPorCerda.values().stream()
                            .mapToLong(LocalDate::toEpochDay)
                            .average()
                            .orElse(0)
            );
            LocalDate fechaPromedioBanda = LocalDate.ofEpochDay(promedioEpochDay);
            String nombreBanda = listaBanda.get(0).getCerda().getBanda().getNombreBanda();

            agregarEvento(eventos, fechaPromedioBanda, "BANDA_INSEMINACION", "Promedio Inseminación " + nombreBanda, bandaId, nombreBanda, "PROMEDIO_BANDA");
            agregarEvento(eventos, fechaPromedioBanda.plusDays(19), "BANDA_RECELO_1", "Recelo 1 Colectivo (" + nombreBanda + ")", bandaId, nombreBanda, "PROMEDIO_BANDA");
            agregarEvento(eventos, fechaPromedioBanda.plusDays(39), "BANDA_RECELO_2", "Recelo 2 Colectivo (" + nombreBanda + ")", bandaId, nombreBanda, "PROMEDIO_BANDA");
            agregarEvento(eventos, fechaPromedioBanda.plusDays(80), "BANDA_GLASSER", "Vacuna Glasser (" + nombreBanda + ")", bandaId, nombreBanda, "PROMEDIO_BANDA");
            agregarEvento(eventos, fechaPromedioBanda.plusDays(98), "BANDA_CONCENTRADO", "Aumento Concentrado (" + nombreBanda + ")", bandaId, nombreBanda, "PROMEDIO_BANDA");
            agregarEvento(eventos, fechaPromedioBanda.plusDays(100), "BANDA_ECOLI", "Vacuna E. coli (" + nombreBanda + ")", bandaId, nombreBanda, "PROMEDIO_BANDA");
            agregarEvento(eventos, fechaPromedioBanda.plusDays(107), "BANDA_PURGA", "Purga Colectiva (" + nombreBanda + ")", bandaId, nombreBanda, "PROMEDIO_BANDA");
            agregarEvento(eventos, fechaPromedioBanda.plusDays(110), "BANDA_PARIDERAS", "Traslado a Parideras (" + nombreBanda + ")", bandaId, nombreBanda, "PROMEDIO_BANDA");
            agregarEvento(eventos, fechaPromedioBanda.plusDays(114), "BANDA_PARTO", "Parto Estimado (" + nombreBanda + ")", bandaId, nombreBanda, "PROMEDIO_BANDA");
        }

        Map<Long, List<Parto>> partosPorBanda = partos.stream()
                .filter(p -> p.getBanda() != null)
                .filter(p -> p.getCerda() == null || !p.getCerda().estaEnPapelera())
                .filter(p -> filtroBandas == null || filtroBandas.contains(p.getBanda().getId()))
                .collect(Collectors.groupingBy(p -> p.getBanda().getId()));

        for (Map.Entry<Long, List<Parto>> entry : partosPorBanda.entrySet()) {
            Long bandaId = entry.getKey();
            List<Parto> listaPartos = entry.getValue();
            long promedioParto = Math.round(
                    listaPartos.stream().mapToLong(p -> p.getFechaPartoReal().toEpochDay()).average().orElse(0)
            );
            LocalDate fechaPartoBanda = LocalDate.ofEpochDay(promedioParto);
            String nombreBanda = listaPartos.get(0).getBanda().getNombreBanda();

            agregarEvento(eventos, fechaPartoBanda.plusDays(1), "LOTE_DHA", "Día 1 Lechones: DHA (" + nombreBanda + ")", bandaId, nombreBanda, "LOTE_BANDA");
            agregarEvento(eventos, fechaPartoBanda.plusDays(7), "LOTE_F1", "Día 7 Lechones: Concentrado F1 (" + nombreBanda + ")", bandaId, nombreBanda, "LOTE_BANDA");
            agregarEvento(eventos, fechaPartoBanda.plusDays(12), "LOTE_PARVO", "Día 12: Vacuna Parvo (" + nombreBanda + ")", bandaId, nombreBanda, "LOTE_BANDA");
            agregarEvento(eventos, fechaPartoBanda.plusDays(19), "LOTE_VACUNAS", "Día 19: Micoplasma+Circo+Glasser+Chapetas (" + nombreBanda + ")", bandaId, nombreBanda, "LOTE_BANDA");
            agregarEvento(eventos, fechaPartoBanda.plusDays(21), "LOTE_DESTETE", "Día 21: Destete con Antibiótico (" + nombreBanda + ")", bandaId, nombreBanda, "LOTE_BANDA");
        }

        eventos.sort(Comparator.comparing(CalendarioEventoDTO::fecha));
        return eventos;
    }

    private void agregarEvento(List<CalendarioEventoDTO> lista, LocalDate fecha, String tipo, String desc, Long bandaId, String nombreBanda, String serial) {
        if (fecha != null) {
            lista.add(new CalendarioEventoDTO(fecha, tipo, desc + " - " + serial, bandaId, nombreBanda, serial));
        }
    }
}