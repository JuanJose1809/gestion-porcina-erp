package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.CerdaRequestDTO;
import com.finca.gestionfinca.Dto.CerdaResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.*;
import com.finca.gestionfinca.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CerdaService {

    private final CerdaRepository cerdaRepository;
    private final BandaRepository bandaRepository;
    private final InseminacionRepository inseminacionRepository;
    private final PartoRepository partoRepository;
    private final LoteLechonesRepository loteLechonesRepository;
    private final LechonRepository lechonRepository;

    @Transactional
    public CerdaResponseDTO registrarCerda(CerdaRequestDTO request) {
        String serialLimpio = request.serial().trim().toUpperCase();
        String ubicacionLimpia = normalizarUbicacion(request.ubicacion());

        if (cerdaRepository.existsBySerial(serialLimpio)) {
            throw new IllegalArgumentException("Ya existe una cerda registrada con el serial: " + serialLimpio);
        }

        validarUbicacionDisponible(ubicacionLimpia, null);

        Banda banda = bandaRepository.findById(request.bandaId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + request.bandaId()));

        Cerda cerda = new Cerda();
        cerda.setSerial(serialLimpio);
        cerda.setUbicacion(ubicacionLimpia);
        cerda.setEstado(request.estado());
        cerda.setCalidad(request.calidad());
        cerda.setMotivoBajaCalidad(request.motivoBajaCalidad());
        cerda.setBanda(banda);

        if (request.estado() == EstadoCerda.CON_PRODUCTO) {
            cerda.setFechaInicioProducto(LocalDate.now());
        } else if (request.estado() == EstadoCerda.EN_CALOR) {
            cerda.setFechaInicioCalor(LocalDate.now());
        }

        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional(readOnly = true)
    public List<CerdaResponseDTO> obtenerTodasLasCerdas() {
        return cerdaRepository.findAll().stream()
                .map(this::mapearADTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public CerdaResponseDTO obtenerPorSerial(String serial) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + serial));
        return mapearADTO(cerda);
    }

    @Transactional
    public CerdaResponseDTO actualizarCerda(String serial, CerdaRequestDTO request) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + serial));

        String ubicacionLimpia = normalizarUbicacion(request.ubicacion());
        validarUbicacionDisponible(ubicacionLimpia, cerda.getUbicacion());

        Banda banda = bandaRepository.findById(request.bandaId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + request.bandaId()));

        cerda.setUbicacion(ubicacionLimpia);
        cerda.setEstado(request.estado());
        cerda.setCalidad(request.calidad());
        cerda.setMotivoBajaCalidad(request.motivoBajaCalidad());
        cerda.setBanda(banda);

        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO iniciarProducto(String serial, LocalDate fechaInicio) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));

        if (cerda.getEstado() != EstadoCerda.VACIA) {
            throw new IllegalStateException("Solo se puede aplicar producto a cerdas VACÍAS. Estado actual: " + cerda.getEstado());
        }

        cerda.setEstado(EstadoCerda.CON_PRODUCTO);
        cerda.setFechaInicioProducto(fechaInicio != null ? fechaInicio : LocalDate.now());
        cerda.setFechaInicioCalor(null);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO detenerProductoYEntrarEnCalor(String serial, LocalDate fechaFinProducto) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));

        if (cerda.getEstado() != EstadoCerda.CON_PRODUCTO) {
            throw new IllegalStateException("La cerda no tiene un producto activo para suspender.");
        }

        cerda.setEstado(EstadoCerda.EN_CALOR);
        cerda.setFechaInicioCalor(fechaFinProducto != null ? fechaFinProducto : LocalDate.now());
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO cancelarCalorPorError(String serial) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));

        if (cerda.getEstado() != EstadoCerda.EN_CALOR) {
            throw new IllegalStateException("La cerda no está en estado EN_CALOR.");
        }

        cerda.setEstado(cerda.getFechaInicioProducto() != null ? EstadoCerda.CON_PRODUCTO : EstadoCerda.VACIA);
        cerda.setFechaInicioCalor(null);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO registrarRecelo(String serial, boolean quedoPrenada, Long nuevaBandaId) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));

        if (cerda.getEstado() != EstadoCerda.INSEMINADA && cerda.getEstado() != EstadoCerda.GESTACION) {
            throw new IllegalStateException("Solo se puede validar recelo en cerdas INSEMINADAS o en GESTACIÓN.");
        }

        List<Inseminacion> historial = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(serial);
        if (!historial.isEmpty()) {
            Inseminacion ultima = historial.get(0);
            int actual = ultima.getRecelosValidados() != null ? ultima.getRecelosValidados() : 0;
            if (quedoPrenada) {
                ultima.setRecelosValidados(Math.min(2, actual + 1));
                if (ultima.getRecelosValidados() >= 2) {
                    ultima.setExitoso(true);
                }
            } else {
                ultima.setExitoso(false);
            }
            inseminacionRepository.save(ultima);
        }

        if (quedoPrenada) {
            cerda.setEstado(EstadoCerda.GESTACION);
        } else {
            if (nuevaBandaId != null) {
                Banda nuevaBanda = bandaRepository.findById(nuevaBandaId)
                        .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + nuevaBandaId));
                cerda.setBanda(nuevaBanda);
            }
            cerda.setEstado(EstadoCerda.VACIA);
            cerda.setFechaInicioProducto(null);
            cerda.setFechaInicioCalor(null);
        }

        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO trasladarUbicacion(String serial, String nuevaUbicacion) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));

        String ubicacionLimpia = normalizarUbicacion(nuevaUbicacion);
        validarUbicacionDisponible(ubicacionLimpia, cerda.getUbicacion());

        cerda.setUbicacion(ubicacionLimpia);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO cambiarBanda(String serial, Long nuevaBandaId) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));

        Banda nuevaBanda = bandaRepository.findById(nuevaBandaId)
                .orElseThrow(() -> new ResourceNotFoundException("Banda no encontrada: " + nuevaBandaId));

        cerda.setBanda(nuevaBanda);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public CerdaResponseDTO destetarCerda(String serial, String nuevoCorral) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("Cerda no encontrada: " + serial));

        if (cerda.getEstado() != EstadoCerda.LACTANCIA) {
            throw new IllegalStateException("Solo se puede destetar una cerda que esté en estado LACTANCIA.");
        }

        String corralLimpio = normalizarUbicacion(nuevoCorral);
        if (!corralLimpio.startsWith("CORRAL")) {
            throw new IllegalArgumentException("Al destetar, la madre debe pasar a un CORRAL (1-200), no a una paridera.");
        }

        validarUbicacionDisponible(corralLimpio, cerda.getUbicacion());

        cerda.setEstado(EstadoCerda.VACIA);
        cerda.setUbicacion(corralLimpio);
        cerda.setFechaInicioProducto(null);
        cerda.setFechaInicioCalor(null);
        return mapearADTO(cerdaRepository.save(cerda));
    }

    @Transactional
    public void eliminarCerda(String serial) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + serial));

        Long bandaId = cerda.getBanda() != null ? cerda.getBanda().getId() : null;

        // 1. Eliminar partos y lechones asociados a esta cerda
        List<Parto> partosCerda = partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(serial);
        if (!partosCerda.isEmpty()) {
            Set<Long> partoIds = partosCerda.stream().map(Parto::getId).collect(Collectors.toSet());
            List<Lechon> lechonesCerda = lechonRepository.findAll().stream()
                    .filter(l -> l.getParto() != null && partoIds.contains(l.getParto().getId()))
                    .toList();
            lechonRepository.deleteAll(lechonesCerda);
            partoRepository.deleteAll(partosCerda);
        }

        // 2. Eliminar historial de inseminaciones de esta cerda
        List<Inseminacion> inseminacionesCerda = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(serial);
        if (!inseminacionesCerda.isEmpty()) {
            inseminacionRepository.deleteAll(inseminacionesCerda);
        }

        // 3. Eliminar la cerda
        cerdaRepository.delete(cerda);
        cerdaRepository.flush();

        // 4. Si se eliminaron TODAS las cerdas, limpiar todos los lotes, partos e inseminaciones para empezar desde cero
        if (cerdaRepository.count() == 0) {
            lechonRepository.deleteAll();
            loteLechonesRepository.deleteAll();
            partoRepository.deleteAll();
            inseminacionRepository.deleteAll();
        } else if (bandaId != null) {
            // Si la banda se quedó sin partos, limpiar sus lotes vacíos
            boolean bandaTienePartos = partoRepository.findAll().stream()
                    .anyMatch(p -> p.getBanda() != null && p.getBanda().getId().equals(bandaId));
            if (!bandaTienePartos) {
                List<LoteLechones> lotesBanda = loteLechonesRepository.findByBandaId(bandaId);
                for (LoteLechones lote : lotesBanda) {
                    List<Lechon> lechonesLote = lechonRepository.findByLoteId(lote.getId());
                    lechonRepository.deleteAll(lechonesLote);
                }
                loteLechonesRepository.deleteAll(lotesBanda);
            }
        }
    }

    private String normalizarUbicacion(String ubicacion) {
        if (ubicacion == null) return "";
        String limpia = ubicacion.trim().toUpperCase().replaceAll("\\s+", " ");
        if (limpia.matches("^CORRAL\\d+$")) return limpia.replace("CORRAL", "CORRAL ");
        if (limpia.matches("^PARIDERA\\d+$")) return limpia.replace("PARIDERA", "PARIDERA ");
        return limpia;
    }

    private void validarUbicacionDisponible(String ubicacionDestino, String ubicacionActual) {
        String destinoNorm = normalizarUbicacion(ubicacionDestino);
        String actualNorm = normalizarUbicacion(ubicacionActual);
        if (destinoNorm.equalsIgnoreCase(actualNorm)) return;
        String sinEspacio = destinoNorm.replace(" ", "");
        if (cerdaRepository.existsByUbicacionIgnoreCase(destinoNorm)
                || cerdaRepository.existsByUbicacionIgnoreCase(sinEspacio)) {
            throw new IllegalArgumentException("La ubicación " + destinoNorm + " ya está ocupada por otra cerda.");
        }
    }

    private CerdaResponseDTO mapearADTO(Cerda cerda) {
        int recelosValidados = 0;
        if (cerda.getEstado() == EstadoCerda.INSEMINADA || cerda.getEstado() == EstadoCerda.GESTACION) {
            List<Inseminacion> historial = inseminacionRepository.findByCerdaSerialOrderByFechaInseminacionDesc(cerda.getSerial());
            if (!historial.isEmpty() && historial.get(0).getRecelosValidados() != null) {
                recelosValidados = historial.get(0).getRecelosValidados();
            }
        }

        return new CerdaResponseDTO(
                cerda.getId(),
                cerda.getSerial(),
                cerda.getUbicacion(),
                cerda.getEstado(),
                cerda.getCalidad(),
                cerda.getMotivoBajaCalidad(),
                cerda.getBanda() != null ? cerda.getBanda().getId() : null,
                cerda.getBanda() != null ? cerda.getBanda().getNombreBanda() : "Sin Banda",
                cerda.getFechaInicioProducto(),
                cerda.getFechaInicioCalor(),
                recelosValidados
        );
    }
}