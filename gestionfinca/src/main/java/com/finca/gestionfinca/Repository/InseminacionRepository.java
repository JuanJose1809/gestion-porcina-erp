package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Inseminacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InseminacionRepository extends JpaRepository<Inseminacion, Long> {

    // Obtener todo el historial de inseminaciones de una cerda por su serial
    List<Inseminacion> findByCerdaSerialOrderByFechaInseminacionDesc(String serial);
}