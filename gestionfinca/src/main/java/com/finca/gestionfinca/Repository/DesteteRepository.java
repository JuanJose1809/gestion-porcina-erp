package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Destete;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DesteteRepository extends JpaRepository<Destete, Long> {
    List<Destete> findByCerdaIdOrderByFechaDesteteDesc(Long cerdaId);
    List<Destete> findByPartoId(Long partoId);
    List<Destete> findByLoteIdOrderByFechaDesteteDesc(Long loteId);
}
