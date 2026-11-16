package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.CerdaRequestDTO;
import com.finca.gestionfinca.Dto.CerdaResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.Cerda;
import com.finca.gestionfinca.Repository.BandaRepository;
import com.finca.gestionfinca.Repository.CerdaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.finca.gestionfinca.Model.Banda; // O com.finca.gestionfinca.model.Banda

import java.util.List;

@Service
@RequiredArgsConstructor
public class CerdaService {

    private final CerdaRepository cerdaRepository;
    private final BandaRepository bandaRepository;

    public CerdaResponseDTO registrarCerda(CerdaRequestDTO request) {

        // 1. Validar si el serial ya existe
        if (cerdaRepository.existsBySerial(request.serial())) {
            throw new RuntimeException("Ya existe una cerda registrada con el serial: " + request.serial());
        }

        // 2. Buscar la Banda en la base de datos
        Banda banda = bandaRepository.findById(request.bandaId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + request.bandaId()));

        // 3. Crear la entidad Cerda y asignarle sus atributos a partir de request y banda
        Cerda cerda = new Cerda();
        cerda.setSerial(request.serial());
        cerda.setUbicacion(request.ubicacion());
        cerda.setEstado(request.estado());
        cerda.setCalidad(request.calidad());
        cerda.setMotivoBajaCalidad(request.motivoBajaCalidad());
        cerda.setBanda(banda); // <--- Le pasamos el objeto Banda que encontramos en el Paso 2
        // 4. Guardar en PostgreSQL
        Cerda cerdaGuardada = cerdaRepository.save(cerda);

        // 5. Retornar el CerdaResponseDTO con los datos de cerdaGuardada
        return new CerdaResponseDTO(
                cerdaGuardada.getId(),
                cerdaGuardada.getSerial(),
                cerdaGuardada.getUbicacion(),
                cerdaGuardada.getEstado(),
                cerdaGuardada.getCalidad(),
                cerdaGuardada.getMotivoBajaCalidad(),
                cerdaGuardada.getBanda().getId(),
                cerdaGuardada.getBanda().getNombreBanda()

        );
    }
    public List<CerdaResponseDTO> obtenerTodasLasCerdas() {
        return cerdaRepository.findAll().stream()
                .map(cerda -> new CerdaResponseDTO(
                        cerda.getId(),
                        cerda.getSerial(),
                        cerda.getUbicacion(),
                        cerda.getEstado(),
                        cerda.getCalidad(),
                        cerda.getMotivoBajaCalidad(),
                        cerda.getBanda().getId(),
                        cerda.getBanda().getNombreBanda()
                ))
                .toList();
    }
    public CerdaResponseDTO obtenerPorSerial(String serial) {
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + serial));

        return new CerdaResponseDTO(
                cerda.getId(),
                cerda.getSerial(),
                cerda.getUbicacion(),
                cerda.getEstado(),
                cerda.getCalidad(),
                cerda.getMotivoBajaCalidad(),
                cerda.getBanda().getId(),
                cerda.getBanda().getNombreBanda()
        );
    }
    public CerdaResponseDTO actualizarCerda(String serial, CerdaRequestDTO request) {
        // 1. Buscar la cerda existente
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + serial));

        // 2. Buscar la nueva banda (en caso de que haya sido cambiada de grupo)
        Banda banda = bandaRepository.findById(request.bandaId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + request.bandaId()));

        // 3. Actualizar los campos permitidos
        cerda.setUbicacion(request.ubicacion());
        cerda.setEstado(request.estado());
        cerda.setCalidad(request.calidad());
        cerda.setMotivoBajaCalidad(request.motivoBajaCalidad());
        cerda.setBanda(banda);

        // 4. Guardar los cambios (Hibernate ejecutará un UPDATE)
        Cerda cerdaActualizada = cerdaRepository.save(cerda);

        // 5. Retornar el DTO de respuesta
        return new CerdaResponseDTO(
                cerdaActualizada.getId(),
                cerdaActualizada.getSerial(),
                cerdaActualizada.getUbicacion(),
                cerdaActualizada.getEstado(),
                cerdaActualizada.getCalidad(),
                cerdaActualizada.getMotivoBajaCalidad(),
                cerdaActualizada.getBanda().getId(),
                cerdaActualizada.getBanda().getNombreBanda()
        );
    }
    public void eliminarCerda(String serial) {
        // 1. Buscar la cerda o lanzar ResourceNotFoundException si no existe
        Cerda cerda = cerdaRepository.findBySerial(serial)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + serial));

        // 2. Eliminar la entidad de PostgreSQL
        // (Escribe la línea para eliminar usando cerdaRepository)
        cerdaRepository.delete(cerda);
    }
}