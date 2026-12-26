package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Lechon;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface LechonRepository extends JpaRepository<Lechon, Long> {
    List<Lechon> findByLoteId(Long loteId);
    List<Lechon> findByPartoId(Long partoId);
    List<Lechon> findByCerdaActualId(Long cerdaId);
    List<Lechon> findByDesteteId(Long desteteId);
    List<Lechon> findByPartoIdIn(Collection<Long> partoIds);
}
