package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Cerda;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CerdaRepository extends JpaRepository<Cerda, Long> {
    Optional<Cerda> findBySerial(String serial);
    boolean existsBySerial(String serial);

    // Cerdas activas (fuera de la papelera)
    List<Cerda> findByFechaEliminacionIsNull();
    List<Cerda> findByBandaIdAndFechaEliminacionIsNull(Long bandaId);
    boolean existsByUbicacionIgnoreCaseAndFechaEliminacionIsNull(String ubicacion);

    // Papelera
    List<Cerda> findByFechaEliminacionIsNotNullOrderByFechaEliminacionDesc();
    List<Cerda> findByFechaEliminacionLessThanEqual(LocalDate fechaLimite);
}
