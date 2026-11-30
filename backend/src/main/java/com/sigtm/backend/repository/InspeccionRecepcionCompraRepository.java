package com.sigtm.backend.repository;

import com.sigtm.backend.model.InspeccionRecepcionCompra;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InspeccionRecepcionCompraRepository extends JpaRepository<InspeccionRecepcionCompra, Long> {
    List<InspeccionRecepcionCompra> findByReceiptIdOrderByInspectedAtDesc(Long receiptId);

    /** Recupera una inspección solo si pertenece a la recepción indicada. */
    @EntityGraph(attributePaths = {"receipt", "product"})
    Optional<InspeccionRecepcionCompra> findByIdAndReceiptId(Long id, Long receiptId);
}
