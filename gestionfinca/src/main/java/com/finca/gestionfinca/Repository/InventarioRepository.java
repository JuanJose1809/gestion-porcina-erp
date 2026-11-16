// 3. InventarioRepository.java
package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Inventario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface InventarioRepository extends JpaRepository<Inventario, Long> {
    Optional<Inventario> findByNombreProductoIgnoreCase(String nombreProducto);
}