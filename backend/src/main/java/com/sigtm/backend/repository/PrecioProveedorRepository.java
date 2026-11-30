package com.sigtm.backend.repository;

import com.sigtm.backend.model.PrecioProveedor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface PrecioProveedorRepository extends JpaRepository<PrecioProveedor, Long> {
    /**
     * Proveedor y producto se cargan con la consulta porque la aplicación usa
     * {@code open-in-view: false}: sin este grafo, el serializador JSON
     * recibiría proxies LAZY sin sesión.
     */
    @EntityGraph(attributePaths = {"supplier", "product"})
    Optional<PrecioProveedor> findBySupplierIdAndProductId(Long supplierId, Long productId);

    @EntityGraph(attributePaths = {"supplier", "product"})
    List<PrecioProveedor> findByProductIdAndActiveTrueOrderByUnitPriceAsc(Long productId);
}
