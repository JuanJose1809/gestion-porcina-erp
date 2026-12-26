package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.EditarLechonesRequestDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Correcciones a mano de un lote: sus cerdos y su papelera.
 * Al corregir un cerdo se actualiza todo lo que depende de él: el conteo del lote,
 * los nacidos vivos del parto, las muertes de la madre y la estadística del destete.
 */
@Service
@RequiredArgsConstructor
public class LoteEdicionService {

    private static final Set<String> GENEROS = Set.of("MACHO", "HEMBRA", "SIN_DATO");
    private static final String SIN_CAUSA = "SIN_CAUSA";

    private final LoteLechonesRepository loteRepository;
    private final LechonRepository lechonRepository;
    private final PartoRepository partoRepository;
    private final CerdaService cerdaService;
    private final PartoService partoService;
    private final DesteteService desteteService;

    // ==========================================
    // CERDOS
    // ==========================================

    @Transactional
    public void editarLechones(Long loteId, EditarLechonesRequestDTO req) {
        LoteLechones lote = buscarActivo(loteId);
        Set<Destete> destetesAfectados = new LinkedHashSet<>();
        Set<Parto> partosAfectados = new LinkedHashSet<>();

        for (EditarLechonesRequestDTO.LechonDTO dto : req.lechones()) {
            Lechon lechon = buscarEnLote(dto.id(), loteId);
            corregirSexoYPesos(lechon, dto, destetesAfectados, partosAfectados);
            corregirEstado(lechon, dto.estado(), lote);
            lechonRepository.save(lechon);
        }

        for (Long id : new LinkedHashSet<>(req.eliminados() != null ? req.eliminados() : List.<Long>of())) {
            Lechon lechon = buscarEnLote(id, loteId);
            Parto parto = lechon.getParto();
            if (parto != null) {
                int otros = parto.getNacidosMuertos() + parto.getSacrificados() + parto.getMomias();
                if (parto.getNacidosVivos() + otros <= 1) {
                    throw new IllegalArgumentException("Es el único cerdo de ese parto. "
                            + "Borra el parto desde el botón Editar de la cerda.");
                }
                parto.setNacidosVivos(Math.max(0, parto.getNacidosVivos() - 1));
                partosAfectados.add(parto);
            }
            if (lechon.getDestete() != null) destetesAfectados.add(lechon.getDestete());
            sumarMuerteAMadre(lechon, -1);
            if (estaVivo(lechon)) partoService.cambiarCantidadLote(lote, -1);
            lechonRepository.delete(lechon);
        }

        partosAfectados.forEach(this::recalcularPesoPromedio);
        destetesAfectados.forEach(desteteService::recalcularPesos);
    }

    private void corregirSexoYPesos(Lechon lechon, EditarLechonesRequestDTO.LechonDTO dto,
                                    Set<Destete> destetes, Set<Parto> partos) {
        if (dto.genero() == null || !GENEROS.contains(dto.genero())) {
            throw new IllegalArgumentException("Escoge si el cerdo es macho o hembra.");
        }
        lechon.setGenero(dto.genero());

        BigDecimal alNacer = dto.pesoNacimiento() != null && dto.pesoNacimiento().signum() == 0 ? null : dto.pesoNacimiento();
        if (alNacer != null && alNacer.signum() < 0) {
            throw new IllegalArgumentException("El peso no puede ser negativo.");
        }
        if (cambio(alNacer, lechon.getPesoNacimiento())) {
            lechon.setPesoNacimiento(alNacer);
            if (lechon.getParto() != null) partos.add(lechon.getParto());
            if (lechon.getDestete() != null) destetes.add(lechon.getDestete());
        }

        if (lechon.getPesoDestete() != null) {
            if (dto.pesoDestete() == null || dto.pesoDestete().signum() <= 0) {
                throw new IllegalArgumentException("Un cerdo destetado no puede quedar sin peso de destete.");
            }
            if (cambio(dto.pesoDestete(), lechon.getPesoDestete())) {
                lechon.setPesoDestete(dto.pesoDestete());
                if (lechon.getDestete() != null) destetes.add(lechon.getDestete());
            }
        }

        BigDecimal actual = lechon.getPesoDestete() != null ? lechon.getPesoDestete() : lechon.getPesoNacimiento();
        lechon.setPesoActual(actual != null ? actual : BigDecimal.ZERO);
    }

    /** Permite deshacer una muerte registrada por error o cambiarle la causa. */
    private void corregirEstado(Lechon lechon, String nuevo, LoteLechones lote) {
        if (nuevo == null || nuevo.equals(estadoVisible(lechon))) return;

        boolean estabaVivo = estaVivo(lechon);
        sumarMuerteAMadre(lechon, -1);
        if ("VIVO".equals(nuevo)) {
            lechon.setEstado("VIVO");
            lechon.setCausaMuerte(null);
            lechon.setFechaMuerte(null);
        } else {
            lechon.setCausaMuerte(leerCausa(nuevo));
            lechon.setEstado("MUERTO");
            if (lechon.getFechaMuerte() == null) lechon.setFechaMuerte(LocalDate.now());
        }
        sumarMuerteAMadre(lechon, 1);

        if (estabaVivo != estaVivo(lechon)) {
            partoService.cambiarCantidadLote(lote, estabaVivo ? -1 : 1);
        }
    }

    private CausaMuerte leerCausa(String texto) {
        return Arrays.stream(CausaMuerte.values()).filter(c -> c.name().equals(texto)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Escoge la causa de la muerte."));
    }

    private void sumarMuerteAMadre(Lechon lechon, int cantidad) {
        if (lechon.getCausaMuerte() == null || !lechon.getCausaMuerte().afectaMadre()) return;
        Cerda madre = LechonService.madreResponsable(lechon);
        if (madre != null) cerdaService.ajustarLechonesMuertosPorMadre(madre, cantidad);
    }

    private void recalcularPesoPromedio(Parto parto) {
        List<BigDecimal> pesos = lechonRepository.findByPartoId(parto.getId()).stream()
                .map(Lechon::getPesoNacimiento).filter(Objects::nonNull).toList();
        BigDecimal total = pesos.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        parto.setPesoPromedioNacimiento(pesos.isEmpty() ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(pesos.size()), 2, RoundingMode.HALF_UP));
        partoRepository.save(parto);
    }

    // ==========================================
    // PAPELERA DE LOTES
    // ==========================================

    /**
     * Un lote en la papelera no se borra solo a los 15 días, como las cerdas: sus cerdos guardan
     * las causas de muerte que salen en las estadísticas de las madres.
     */
    @Transactional
    public void enviarAPapelera(Long loteId) {
        LoteLechones lote = buscarActivo(loteId);
        lote.setFechaEliminacion(LocalDate.now());
        loteRepository.save(lote);
    }

    @Transactional
    public void restaurar(Long loteId) {
        LoteLechones lote = buscarEnPapelera(loteId);
        lote.setFechaEliminacion(null);
        loteRepository.save(lote);
    }

    /** Borra el lote y sus cerdos. Los partos y los destetes quedan en el historial de cada cerda. */
    @Transactional
    public void eliminarDefinitivamente(Long loteId) {
        LoteLechones lote = buscarEnPapelera(loteId);
        List<Lechon> lechones = lechonRepository.findByLoteId(loteId);
        lechones.forEach(l -> sumarMuerteAMadre(l, -1));
        lechonRepository.deleteAll(lechones);
        loteRepository.delete(lote);
    }

    // ==========================================
    // AUXILIARES
    // ==========================================

    public static String estadoVisible(Lechon lechon) {
        if ("VIVO".equals(lechon.getEstado())) return "VIVO";
        return lechon.getCausaMuerte() != null ? lechon.getCausaMuerte().name() : SIN_CAUSA;
    }

    private LoteLechones buscar(Long id) {
        return loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado: " + id));
    }

    private LoteLechones buscarActivo(Long id) {
        LoteLechones lote = buscar(id);
        if (lote.estaEnPapelera()) {
            throw new IllegalStateException(lote.getSerialLote() + " está en la papelera. Restáuralo primero.");
        }
        return lote;
    }

    private LoteLechones buscarEnPapelera(Long id) {
        LoteLechones lote = buscar(id);
        if (!lote.estaEnPapelera()) {
            throw new IllegalStateException(lote.getSerialLote() + " no está en la papelera.");
        }
        return lote;
    }

    private Lechon buscarEnLote(Long id, Long loteId) {
        return lechonRepository.findById(id).filter(l -> l.getLote().getId().equals(loteId))
                .orElseThrow(() -> new ResourceNotFoundException("Uno de los cerdos ya no está en este lote. Vuelve a abrirlo."));
    }

    private boolean estaVivo(Lechon lechon) {
        return "VIVO".equals(lechon.getEstado());
    }

    private boolean cambio(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? a != b : a.compareTo(b) != 0;
    }
}
