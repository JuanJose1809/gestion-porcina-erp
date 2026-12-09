package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.GastoGeneralRequestDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.GastoGeneral;
import com.finca.gestionfinca.Repository.GastoGeneralRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GastoGeneralService {

    private final GastoGeneralRepository gastoRepository;

    @Transactional
    public GastoGeneral registrarGasto(GastoGeneralRequestDTO request) {
        GastoGeneral gasto = new GastoGeneral();
        gasto.setSerialComprobante(request.serialComprobante());
        gasto.setDescripcion(request.descripcion());
        gasto.setValor(request.valor());
        gasto.setFechaGasto(request.fechaGasto());
        return gastoRepository.save(gasto);
    }

    @Transactional
    public GastoGeneral modificarGasto(Long id, GastoGeneralRequestDTO request) {
        GastoGeneral gasto = gastoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gasto no encontrado ID: " + id));
        gasto.setSerialComprobante(request.serialComprobante());
        gasto.setDescripcion(request.descripcion());
        gasto.setValor(request.valor());
        gasto.setFechaGasto(request.fechaGasto());
        return gastoRepository.save(gasto);
    }

    @Transactional(readOnly = true)
    public List<GastoGeneral> filtrarPorFechas(LocalDate inicio, LocalDate fin) {
        if (inicio.isAfter(fin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la fecha final.");
        }
        return gastoRepository.findByFechaGastoBetweenOrderByFechaGastoDesc(inicio, fin);
    }
}