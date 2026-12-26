package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.BajaLechonRequestDTO;
import com.finca.gestionfinca.Dto.LechonResponseDTO;
import com.finca.gestionfinca.Dto.TrasladoLechonesRequestDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** Movimientos de los lechones uno por uno: consultarlos, pasarlos de una cerda a otra y darlos de baja. */
@Service
@RequiredArgsConstructor
public class LechonService {

    private static final int DIAS_MISMA_CAMADA = 45;

    private final LechonRepository lechonRepository;
    private final LoteLechonesRepository loteRepository;
    private final PartoRepository partoRepository;
    private final CerdaService cerdaService;
    private final PartoService partoService;

    @Transactional(readOnly = true)
    public List<LechonResponseDTO> vivosDelLote(Long loteId) {
        return mapear(lechonRepository.findByLoteId(loteId).stream().filter(this::estaVivo).toList());
    }

    @Transactional(readOnly = true)
    public List<LechonResponseDTO> todosLosDelLote(Long loteId) {
        return mapear(lechonRepository.findByLoteId(loteId).stream().sorted(Comparator.comparing(Lechon::getId)).toList());
    }

    /** Los que la cerda está criando ahora: vivos, sin destetar, los haya parido ella u otra. */
    @Transactional(readOnly = true)
    public List<LechonResponseDTO> enLactancia(String serial) {
        return mapear(lactantes(cerdaService.buscarActiva(serial)));
    }

    public List<Lechon> lactantes(Cerda cerda) {
        LocalDate ultimoParto = partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(cerda.getSerial()).stream()
                .findFirst().map(Parto::getFechaPartoReal).orElse(null);
        if (cerda.getEstado() != EstadoCerda.LACTANCIA || ultimoParto == null) return List.of();
        // Los de un ciclo anterior que se destetaron sin pesar no pueden colarse en este.
        LocalDate desde = ultimoParto.minusDays(DIAS_MISMA_CAMADA);
        return lechonRepository.findByCerdaActualId(cerda.getId()).stream()
                .filter(l -> estaVivo(l) && l.getPesoDestete() == null && !l.getLote().estaEnPapelera())
                .filter(l -> l.getParto() == null || !l.getParto().getFechaPartoReal().isBefore(desde))
                .sorted(Comparator.comparing(Lechon::getId))
                .toList();
    }

    @Transactional
    public void trasladar(TrasladoLechonesRequestDTO req) {
        if (req.lechonIds().isEmpty()) {
            throw new IllegalArgumentException("Escoge los cerdos que se van a trasladar.");
        }
        Cerda destino = cerdaService.buscarActiva(req.serialDestino());
        if (destino.getEstado() != EstadoCerda.LACTANCIA) {
            throw new IllegalArgumentException("Solo una cerda en LACTANCIA puede recibir lechones.");
        }
        LoteLechones loteDestino = loteDeSuCamada(destino);

        for (Long id : new LinkedHashSet<>(req.lechonIds())) {
            Lechon lechon = buscar(id);
            Cerda origen = lechon.getCerdaActual();
            if (origen == null || lactantes(origen).stream().noneMatch(l -> l.getId().equals(id))) {
                throw new IllegalArgumentException("Solo se trasladan cerdos vivos que una cerda esté criando y no se hayan destetado.");
            }
            if (origen.getId().equals(destino.getId())) {
                throw new IllegalArgumentException("Uno de los cerdos ya está con " + destino.getSerial() + ".");
            }
            // Si la otra cerda es de otro lote, el cerdo también cambia de lote.
            LoteLechones loteOrigen = lechon.getLote();
            if (loteDestino != null && !loteDestino.getId().equals(loteOrigen.getId())) {
                partoService.cambiarCantidadLote(loteOrigen, -1);
                partoService.cambiarCantidadLote(loteDestino, 1);
                lechon.setLote(loteDestino);
            }
            lechon.setCerdaActual(destino);
            lechonRepository.save(lechon);
        }
    }

    @Transactional
    public LoteLechones registrarBaja(Long loteId, BajaLechonRequestDTO baja) {
        LoteLechones lote = loteRepository.findById(loteId)
                .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado: " + loteId));
        if (lote.getCantidadCerdosActual() <= 0) {
            throw new IllegalStateException("El lote ya no tiene cerdos activos.");
        }

        boolean tieneRegistros = lechonRepository.findByLoteId(loteId).stream().anyMatch(this::estaVivo);
        if (baja.lechonId() != null) {
            Lechon lechon = buscar(baja.lechonId());
            if (!lechon.getLote().getId().equals(loteId) || !estaVivo(lechon)) {
                throw new IllegalArgumentException("Ese cerdo no está vivo en este lote.");
            }
            lechon.setEstado("MUERTO");
            lechon.setCausaMuerte(baja.causa());
            lechon.setFechaMuerte(LocalDate.now());
            lechonRepository.save(lechon);

            Cerda responsable = madreResponsable(lechon);
            if (baja.causa().afectaMadre() && responsable != null) {
                cerdaService.registrarLechonMuertoPorMadre(responsable.getSerial());
            }
        } else if (tieneRegistros) {
            throw new IllegalArgumentException("Escoge cuál cerdo murió.");
        }

        partoService.cambiarCantidadLote(lote, -1);
        return lote;
    }

    /** Una deformidad viene de la que lo parió; lo demás cuenta para la que lo estaba criando. */
    public static Cerda madreResponsable(Lechon lechon) {
        Cerda biologica = lechon.getParto() != null ? lechon.getParto().getCerda() : null;
        if (lechon.getCausaMuerte() == CausaMuerte.DEFORME || lechon.getCerdaActual() == null) return biologica;
        return lechon.getCerdaActual();
    }

    private LoteLechones loteDeSuCamada(Cerda cerda) {
        return lactantes(cerda).stream().findFirst()
                .or(() -> partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(cerda.getSerial()).stream().findFirst()
                        .flatMap(p -> lechonRepository.findByPartoId(p.getId()).stream().findFirst()))
                .map(Lechon::getLote)
                .filter(lote -> !lote.estaEnPapelera())
                .orElse(null);
    }

    private Lechon buscar(Long id) {
        return lechonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cerdo no encontrado: " + id));
    }

    private boolean estaVivo(Lechon lechon) {
        return "VIVO".equals(lechon.getEstado());
    }

    private List<LechonResponseDTO> mapear(List<Lechon> lechones) {
        Map<Long, List<Long>> camadas = new HashMap<>(); // parto -> ids en orden, para numerarlos siempre igual
        return lechones.stream().map(l -> {
            int numero = 0;
            if (l.getParto() != null) {
                numero = camadas.computeIfAbsent(l.getParto().getId(), p -> lechonRepository.findByPartoId(p).stream()
                        .map(Lechon::getId).sorted().toList()).indexOf(l.getId()) + 1;
            }
            return new LechonResponseDTO(l.getId(), numero, l.getGenero(),
                    l.getParto() != null ? l.getParto().getCerda().getSerial() : null,
                    l.getCerdaActual() != null ? l.getCerdaActual().getSerial() : null,
                    l.getPesoNacimiento(), l.getPesoDestete(), l.getPesoDestete() != null,
                    LoteEdicionService.estadoVisible(l));
        }).toList();
    }
}
