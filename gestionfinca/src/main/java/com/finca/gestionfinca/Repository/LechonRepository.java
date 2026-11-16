// 2. LechonRepository.java
package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Lechon;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LechonRepository extends JpaRepository<Lechon, Long> {
    List<Lechon> findByLoteId(Long loteId);
    List<Lechon> findByPartoId(Long partoId);
}