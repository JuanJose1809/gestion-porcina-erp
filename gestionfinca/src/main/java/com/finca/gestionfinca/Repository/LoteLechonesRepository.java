// 1. LoteLechonesRepository.java
package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.LoteLechones;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LoteLechonesRepository extends JpaRepository<LoteLechones, Long> {
    Optional<LoteLechones> findBySerialLote(String serialLote);
    List<LoteLechones> findByBandaId(Long bandaId);
}