package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.DesteteRequestDTO;
import com.finca.gestionfinca.Dto.DesteteResponseDTO;
import com.finca.gestionfinca.Dto.EditarDesteteRequestDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DesteteService {

    private final DesteteRepository desteteRepository;
    private final LechonRepository lechonRepository;
    private final PartoRepository partoRepository;
    private final CerdaRepository cerdaRepository;
    private final CerdaService cerdaService;
    private final LechonService lechonService;

    /** Pesa los cerdos que la cerda está criando, guarda la estadística y la deja VACÍA y sin banda. */
    @Transactional
    public DesteteResponseDTO registrar(String serial, DesteteRequestDTO req) {
        Cerda cerda = cerdaService.buscarActiva(serial);
        if (cerda.getEstado() != EstadoCerda.LACTANCIA) {
            throw new IllegalStateException("Solo se puede destetar una cerda que esté en LACTANCIA.");
        }
        Parto parto = ultimoParto(cerda);
        if (parto == null) {
            throw new IllegalStateException("La cerda no tiene un parto registrado. Agrégalo desde Editar.");
        }

        List<Lechon> lechones = lechonService.lactantes(cerda);
        Map<Long, BigDecimal> pesos = new HashMap<>();
        req.pesos().forEach(p -> pesos.put(p.lechonId(), p.peso()));
        boolean completos = pesos.size() == lechones.size() && lechones.stream()
                .allMatch(l -> pesos.get(l.getId()) != null && pesos.get(l.getId()).signum() > 0);
        if (!completos) {
            throw new IllegalArgumentException("Falta el peso de algún cerdo, o la camada cambió. "
                    + "Cierra y vuelve a abrir el destete.");
        }

        String jaula = cerdaService.validarNuevaUbicacion(req.nuevaJaula(), cerda.getUbicacion());
        if (!jaula.startsWith("JAULA")) {
            throw new IllegalArgumentException("Al destetar, la madre debe pasar a una JAULA, no a una paridera.");
        }

        for (Lechon lechon : lechones) {
            lechon.setPesoDestete(pesos.get(lechon.getId()));
            lechon.setPesoActual(pesos.get(lechon.getId()));
        }

        Destete destete = new Destete();
        destete.setCerda(cerda);
        destete.setParto(parto);
        destete.setBanda(cerda.getBanda());
        if (!lechones.isEmpty()) {
            destete.setLoteId(lechones.get(0).getLote().getId());
            destete.setSerialLote(lechones.get(0).getLote().getSerialLote());
        }
        calcularPesos(destete, lechones);
        destete.setObservaciones(textoONull(req.observaciones()));
        ponerFecha(destete, req.fechaDestete());
        desteteRepository.save(destete);

        lechones.forEach(l -> l.setDestete(destete));
        lechonRepository.saveAll(lechones);

        cerda.setUbicacion(jaula);
        cerdaService.dejarVacia(cerda, null);
        cerdaRepository.save(cerda);
        return mapear(destete);
    }

    @Transactional
    public void editar(Cerda cerda, Long id, EditarDesteteRequestDTO req) {
        Destete destete = buscar(cerda, id);
        ponerFecha(destete, req.fechaDestete());
        destete.setObservaciones(textoONull(req.observaciones()));
        desteteRepository.save(destete);
    }

    /** Deshace el destete: la cerda vuelve a LACTANCIA con sus cerdos, lista para repetirlo bien. */
    @Transactional
    public void eliminar(Cerda cerda, Long id) {
        Destete destete = buscar(cerda, id);
        if (cerda.getEstado() != EstadoCerda.VACIA || !destete.getParto().getId().equals(ultimoParto(cerda).getId())) {
            throw new IllegalStateException("Este destete no se puede borrar porque la cerda ya empezó otro ciclo.");
        }
        List<Lechon> lechones = lechonRepository.findByDesteteId(id);
        for (Lechon lechon : lechones) {
            lechon.setDestete(null);
            lechon.setPesoDestete(null);
            lechon.setPesoActual(lechon.getPesoNacimiento() != null ? lechon.getPesoNacimiento() : BigDecimal.ZERO);
        }
        lechonRepository.saveAll(lechones);

        cerda.setEstado(EstadoCerda.LACTANCIA);
        cerda.setBanda(destete.getBanda());
        cerdaRepository.save(cerda);
        desteteRepository.delete(destete);
    }

    /** Si se corrige la fecha del parto, cambian los días de lactancia y la ganancia por día. */
    @Transactional
    public void recalcularPorParto(Parto parto) {
        for (Destete destete : desteteRepository.findByPartoId(parto.getId())) {
            ponerFecha(destete, destete.getFechaDestete());
            desteteRepository.save(destete);
        }
    }

    /** Si se corrigió el peso de un cerdo ya destetado, o se quitó uno que no existía. */
    @Transactional
    public void recalcularPesos(Destete destete) {
        calcularPesos(destete, lechonRepository.findByDesteteId(destete.getId()));
        ponerFecha(destete, destete.getFechaDestete());
        desteteRepository.save(destete);
    }

    private void calcularPesos(Destete destete, List<Lechon> lechones) {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal gananciaTotal = BigDecimal.ZERO;
        int conPesoAlNacer = 0;
        for (Lechon lechon : lechones) {
            total = total.add(lechon.getPesoDestete());
            if (lechon.getPesoNacimiento() != null) {
                gananciaTotal = gananciaTotal.add(lechon.getPesoDestete().subtract(lechon.getPesoNacimiento()));
                conPesoAlNacer++;
            }
        }
        destete.setTotalDestetados(lechones.size());
        destete.setPesoTotal(total);
        destete.setPesoPromedio(dividir(total, lechones.size()));
        destete.setGananciaPeso(dividir(gananciaTotal, conPesoAlNacer));
    }

    @Transactional(readOnly = true)
    public List<DesteteResponseDTO> listarPorCerda(Cerda cerda) {
        return desteteRepository.findByCerdaIdOrderByFechaDesteteDesc(cerda.getId()).stream().map(this::mapear).toList();
    }

    public DesteteResponseDTO mapear(Destete d) {
        return new DesteteResponseDTO(d.getId(), d.getCerda().getSerial(), d.getSerialLote(), d.getFechaDestete(),
                d.getDiasLactancia(), d.getTotalDestetados(), d.getPesoTotal(), d.getPesoPromedio(),
                d.getGananciaPeso(), d.getGananciaPorDia(), d.getObservaciones());
    }

    private void ponerFecha(Destete destete, LocalDate fecha) {
        long dias = ChronoUnit.DAYS.between(destete.getParto().getFechaPartoReal(), fecha);
        if (dias < 1) {
            throw new IllegalArgumentException("El destete debe ser después del parto, que fue el "
                    + destete.getParto().getFechaPartoReal() + ".");
        }
        destete.setFechaDestete(fecha);
        destete.setDiasLactancia((int) dias);
        destete.setGananciaPorDia(destete.getGananciaPeso() != null ? dividir(destete.getGananciaPeso(), (int) dias) : null);
    }

    private Destete buscar(Cerda cerda, Long id) {
        return desteteRepository.findByCerdaIdOrderByFechaDesteteDesc(cerda.getId()).stream()
                .filter(d -> d.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Ese destete no existe o no es de esta cerda."));
    }

    private Parto ultimoParto(Cerda cerda) {
        return partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(cerda.getSerial()).stream().findFirst().orElse(null);
    }

    private BigDecimal dividir(BigDecimal valor, int divisor) {
        return divisor == 0 ? null : valor.divide(BigDecimal.valueOf(divisor), 2, RoundingMode.HALF_UP);
    }

    private String textoONull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
