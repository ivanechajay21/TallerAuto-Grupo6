package com.sigtm.backend.repository;

import com.sigtm.backend.model.EvaluacionProveedor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EvaluacionProveedorRepository extends JpaRepository<EvaluacionProveedor, Long> {
    /** Recupera una evaluación solo si pertenece al proveedor indicado. */
    @EntityGraph(attributePaths = {"supplier"})
    Optional<EvaluacionProveedor> findByIdAndSupplierId(Long id, Long supplierId);
    /**
     * El proveedor se carga con la consulta porque la aplicación usa
     * {@code open-in-view: false}: sin este grafo, el serializador JSON
     * recibiría un proxy LAZY sin sesión.
     */
    @EntityGraph(attributePaths = {"supplier"})
    List<EvaluacionProveedor> findBySupplierIdOrderByEvaluationDateDesc(Long supplierId);
}
