package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Banda;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BandaRepository extends JpaRepository<Banda, Long> {
    boolean existsByNombreBandaIgnoreCase(String nombreBanda);
}