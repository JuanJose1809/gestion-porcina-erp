// 4. ConsumoBandaRepository.java
package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.ConsumoBanda;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ConsumoBandaRepository extends JpaRepository<ConsumoBanda, Long> {
    List<ConsumoBanda> findByBandaIdOrderByFechaConsumoDesc(Long bandaId);
}