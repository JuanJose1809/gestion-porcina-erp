package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Parto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PartoRepository extends JpaRepository<Parto, Long> {

    List<Parto> findByCerdaSerialOrderByFechaPartoRealDesc(String serial);

    List<Parto> findByBandaIdOrderByFechaPartoRealDesc(Long bandaId);

    boolean existsByBandaId(Long bandaId);
}
