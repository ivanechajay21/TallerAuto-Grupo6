package com.sigtm.backend.repository;

import com.sigtm.backend.model.NivelAprobacionCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface NivelAprobacionCompraRepository extends JpaRepository<NivelAprobacionCompra, Long> {
    /** Niveles vigentes usados para decidir una aprobación. */
    List<NivelAprobacionCompra> findByActiveTrueOrderByLevelAsc();

    /** Todos los niveles, incluidos los inactivos, para su administración. */
    List<NivelAprobacionCompra> findAllByOrderByLevelAsc();

    /** Busca un nivel por su número, que es único en la tabla. */
    Optional<NivelAprobacionCompra> findByLevel(Integer level);
}
