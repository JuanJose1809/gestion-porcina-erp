package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.PartoRequestDTO;
import com.finca.gestionfinca.Dto.PartoResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.Banda;
import com.finca.gestionfinca.Model.Cerda;
import com.finca.gestionfinca.Model.EstadoCerda;
import com.finca.gestionfinca.Model.Parto;
import com.finca.gestionfinca.Repository.BandaRepository;
import com.finca.gestionfinca.Repository.CerdaRepository;
import com.finca.gestionfinca.Repository.PartoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PartoService {

    private final PartoRepository partoRepository;
    private final CerdaRepository cerdaRepository;
    private final BandaRepository bandaRepository;

    @Transactional
    public PartoResponseDTO registrarParto(PartoRequestDTO request) {
        log.info("Iniciando registro de parto para la cerda: {}", request.serialCerda());

        Cerda cerda = cerdaRepository.findBySerial(request.serialCerda())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cerda con serial: " + request.serialCerda()));

        Banda banda = bandaRepository.findById(request.bandaId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la banda con ID: " + request.bandaId()));

        // 1. Validación de máquina de estados
        if (cerda.getEstado() != EstadoCerda.GESTACION && cerda.getEstado() != EstadoCerda.INSEMINADA) {
            log.warn("Intento inválido de parto para cerda en estado: {}", cerda.getEstado());
            throw new IllegalStateException("La cerda debe estar en GESTACION o INSEMINADA para parir.");
        }

        // 2. Regla de negocio de calidad materna (> 30% de pérdida en camada)
        int perdidos = request.nacidosMuertos() + request.sacrificados() + request.momias();
        int totalNacidos = perdidos + request.nacidosVivos();

        if (totalNacidos > 0 && ((perdidos * 100.0) / totalNacidos) >= 30.0) {
            cerda.setCalidad("BAJA_CALIDAD");
            cerda.setMotivoBajaCalidad("Pérdida superior al 30% en parto: " + request.nacidosMuertos()
                    + " muertos, " + request.sacrificados() + " sacrificados y " + request.momias() + " momias.");
            log.warn("Cerda {} marcada como BAJA_CALIDAD por alta mortalidad en parto.", cerda.getSerial());
        }

        // 3. Actualizar transición de estado biológico de la madre
        cerda.setEstado(EstadoCerda.LACTANCIA);
        cerda.setBanda(banda);
        cerdaRepository.save(cerda);

        // 4. Instanciar y poblar la entidad Parto
        Parto parto = new Parto();
        parto.setCerda(cerda);
        parto.setBanda(banda);
        parto.setFechaPartoReal(request.fechaPartoReal());
        parto.setNacidosVivos(request.nacidosVivos());
        parto.setNacidosMuertos(request.nacidosMuertos());
        parto.setSacrificados(request.sacrificados());
        parto.setMomias(request.momias());
        parto.setPesoPromedioNacimiento(request.pesoPromedioNacimiento());
        parto.setObservaciones(request.observaciones());

        Parto partoGuardado = partoRepository.save(parto);
        log.info("Parto ID {} registrado exitosamente. Próximo destete estimado: {}",
                partoGuardado.getId(), partoGuardado.getFechaDesteteEstimado());

        return mapearADTO(partoGuardado);
    }

    @Transactional(readOnly = true)
    public List<PartoResponseDTO> obtenerPartosPorCerda(String serial) {
        return partoRepository.findByCerdaSerialOrderByFechaPartoRealDesc(serial)
                .stream()
                .map(this::mapearADTO)
                .toList();
    }

    private PartoResponseDTO mapearADTO(Parto p) {
        int totalNacidos = p.getNacidosVivos() + p.getNacidosMuertos() + p.getSacrificados() + p.getMomias();

        return new PartoResponseDTO(
                p.getId(),
                p.getCerda().getSerial(),
                p.getBanda().getId(),
                p.getBanda().getNombreBanda(),
                p.getFechaPartoReal(),
                p.getNacidosVivos(),
                p.getNacidosMuertos(),
                p.getSacrificados(),
                p.getMomias(),
                totalNacidos,
                p.getPesoPromedioNacimiento(),
                p.getObservaciones(),
                p.getFechaVacunaParvo(),
                p.getFechaVacunaVirvaguet(),
                p.getFechaDesteteEstimado()
        );
    }
}