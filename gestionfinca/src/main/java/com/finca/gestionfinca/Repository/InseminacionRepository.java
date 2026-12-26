package com.finca.gestionfinca.Repository;

import com.finca.gestionfinca.Model.Inseminacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InseminacionRepository extends JpaRepository<Inseminacion, Long> {

    // Obtener todo el historial de inseminaciones de una cerda por su serial
    // (si hay dos el mismo día, mañana y tarde, primero la última que se registró)
    @Query("SELECT i FROM Inseminacion i WHERE i.cerda.serial = :serial ORDER BY i.fechaInseminacion DESC, i.id DESC")
    List<Inseminacion> findByCerdaSerialOrderByFechaInseminacionDesc(@Param("serial") String serial);
}