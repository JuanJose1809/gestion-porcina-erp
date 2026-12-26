package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.ConsumoBandaRequestDTO;
import com.finca.gestionfinca.Dto.SimulacionConsumoResponseDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.Banda;
import com.finca.gestionfinca.Model.ConsumoBanda;
import com.finca.gestionfinca.Model.Inventario;
import com.finca.gestionfinca.Model.LoteLechones;
import com.finca.gestionfinca.Repository.BandaRepository;
import com.finca.gestionfinca.Repository.ConsumoBandaRepository;
import com.finca.gestionfinca.Repository.InventarioRepository;
import com.finca.gestionfinca.Repository.LoteLechonesRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConsumoBandaService {

    private final ConsumoBandaRepository consumoRepository;
    private final InventarioRepository inventarioRepository;
    private final BandaRepository bandaRepository;
    private final LoteLechonesRepository loteRepository;

    @Transactional(readOnly = true)
    public SimulacionConsumoResponseDTO simularConsumo(Long inventarioId, BigDecimal cantidadRequerida) {
        Inventario producto = inventarioRepository.findById(inventarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado ID: " + inventarioId));

        // Bloque 1: Simulación previa de stock y costo
        boolean alcanza = producto.getCantidadDisponible().compareTo(cantidadRequerida) >= 0;
        BigDecimal faltante = alcanza
                ? BigDecimal.ZERO
                : cantidadRequerida.subtract(producto.getCantidadDisponible());
        BigDecimal costoEstimado = cantidadRequerida.multiply(producto.getPrecioUnitario())
                .setScale(2, RoundingMode.HALF_UP);

        return new SimulacionConsumoResponseDTO(
                producto.getNombreProducto(),
                producto.getCantidadDisponible(),
                cantidadRequerida,
                alcanza,
                faltante,
                costoEstimado
        );
    }

    @Transactional
    public ConsumoBanda registrarConsumoReal(ConsumoBandaRequestDTO request) {
        Banda banda = bandaRepository.findById(request.bandaId())
                .orElseThrow(() -> new ResourceNotFoundException("Banda no encontrada ID: " + request.bandaId()));

        Inventario producto = inventarioRepository.findById(request.inventarioId())
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado ID: " + request.inventarioId()));

        // Bloque 2: Validación de stock y descuento atómico
        if (producto.getCantidadDisponible().compareTo(request.cantidadUsada()) < 0) {
            log.warn("Stock insuficiente para {}. Disponible: {}, Requerido: {}",
                    producto.getNombreProducto(), producto.getCantidadDisponible(), request.cantidadUsada());
            throw new IllegalStateException("Stock insuficiente de: " + producto.getNombreProducto());
        }

        BigDecimal nuevoStock = producto.getCantidadDisponible().subtract(request.cantidadUsada());
        producto.setCantidadDisponible(nuevoStock);
        inventarioRepository.save(producto);

        // Cálculo financiero congelando precio del momento
        BigDecimal subtotal = request.cantidadUsada().multiply(producto.getPrecioUnitario())
                .setScale(2, RoundingMode.HALF_UP);

        ConsumoBanda consumo = new ConsumoBanda();
        consumo.setBanda(banda);
        consumo.setInventario(producto);
        consumo.setCantidadUsada(request.cantidadUsada());
        consumo.setCostoUnitarioMomento(producto.getPrecioUnitario());
        consumo.setCostoSubtotal(subtotal);
        consumo.setFechaConsumo(LocalDateTime.now());
        consumo.setDescripcionProceso(request.descripcionProceso());

        // Bloque 3: Acumulación en Banda y prorrateo financiero en Lotes de Lechones
        BigDecimal costoActualBanda = Objects.requireNonNullElse(banda.getCostoTotalAcumulado(), BigDecimal.ZERO);
        banda.setCostoTotalAcumulado(costoActualBanda.add(subtotal));
        bandaRepository.save(banda);

        // Las bandas se reutilizan en cada ciclo: un lote que ya no tiene cerdos no debe recibir costos nuevos.
        List<LoteLechones> lotesDeBanda = loteRepository.findByBandaId(banda.getId()).stream()
                .filter(l -> !l.estaEnPapelera())
                .filter(l -> request.loteId() != null
                        ? l.getId().equals(request.loteId())
                        : l.getCantidadCerdosActual() != null && l.getCantidadCerdosActual() > 0)
                .toList();
        if (!lotesDeBanda.isEmpty()) {
            BigDecimal cuotaPorLote = subtotal.divide(BigDecimal.valueOf(lotesDeBanda.size()), 2, RoundingMode.HALF_UP);

            for (LoteLechones lote : lotesDeBanda) {
                BigDecimal nuevoCostoLote = lote.getCostoTotalLote().add(cuotaPorLote);
                lote.setCostoTotalLote(nuevoCostoLote);

                if (lote.getCantidadCerdosActual() != null && lote.getCantidadCerdosActual() > 0) {
                    BigDecimal nuevoCostoPorCerdo = nuevoCostoLote
                            .divide(BigDecimal.valueOf(lote.getCantidadCerdosActual()), 2, RoundingMode.HALF_UP);
                    lote.setCostoPorCerdo(nuevoCostoPorCerdo);
                }
            }
            loteRepository.saveAll(lotesDeBanda);
        }

        log.info("Consumo registrado: {} ({} {}). Costo subtotal ${} cargado a Banda {}",
                producto.getNombreProducto(), request.cantidadUsada(), producto.getUnidadMedida(), subtotal, banda.getNombreBanda());

        return consumoRepository.save(consumo);
    }
}