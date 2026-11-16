// 5. GastoGeneralRepository.java
package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.GastoGeneral;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface GastoGeneralRepository extends JpaRepository<GastoGeneral, Long> {
    List<GastoGeneral> findByFechaGastoBetweenOrderByFechaGastoDesc(LocalDate inicio, LocalDate fin);
}