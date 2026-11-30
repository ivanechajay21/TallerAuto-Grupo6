package com.sigtm.backend.repository;

import com.sigtm.backend.model.SolicitudDemo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Persistencia de solicitudes comerciales de demostración. */
public interface SolicitudDemoRepository extends JpaRepository<SolicitudDemo, Long> {

    List<SolicitudDemo> findAllByOrderByCreatedAtDesc();
}
