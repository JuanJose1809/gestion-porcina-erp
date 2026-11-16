package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.InventarioRequestDTO;
import com.finca.gestionfinca.Exception.ResourceNotFoundException;
import com.finca.gestionfinca.Model.Inventario;
import com.finca.gestionfinca.Repository.InventarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InventarioService {

    private final InventarioRepository inventarioRepository;

    @Transactional
    public Inventario crearOActualizarProducto(InventarioRequestDTO request) {
        Inventario item = new Inventario();
        item.setNombreProducto(request.nombreProducto());
        item.setTipoProducto(request.tipoProducto().toUpperCase());
        item.setCantidadDisponible(request.cantidadDisponible());
        item.setUnidadMedida(request.unidadMedida().toUpperCase());
        item.setPrecioUnitario(request.precioUnitario());
        return inventarioRepository.save(item);
    }

    @Transactional
    public Inventario reabastecerStock(Long id, BigDecimal cantidadComprada, BigDecimal nuevoPrecioUnitario) {
        Inventario item = inventarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado ID: " + id));
        item.setCantidadDisponible(item.getCantidadDisponible().add(cantidadComprada));
        if (nuevoPrecioUnitario != null) {
            item.setPrecioUnitario(nuevoPrecioUnitario);
        }
        return inventarioRepository.save(item);
    }

    @Transactional(readOnly = true)
    public List<Inventario> listarTodo() {
        return inventarioRepository.findAll();
    }
}