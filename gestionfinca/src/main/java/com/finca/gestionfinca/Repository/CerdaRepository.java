package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Cerda;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CerdaRepository extends JpaRepository<Cerda, Long> {

    Optional<Cerda> findBySerial(String serial);

    boolean existsBySerial(String serial);

    boolean existsByUbicacionIgnoreCase(String ubicacion);
}