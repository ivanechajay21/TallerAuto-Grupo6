package com.sigtm.backend.repository;

import com.sigtm.backend.model.NotaCredito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Acceso a datos de las notas de crédito emitidas para anular comprobantes pagados.
 */
@Repository
public interface NotaCreditoRepository extends JpaRepository<NotaCredito, Long> {

    /**
     * Lista las notas de crédito de un comprobante, de la más reciente a la más antigua.
     *
     * @param invoiceId identificador de la factura o boleta anulada.
     * @return las notas de crédito asociadas al comprobante.
     */
    List<NotaCredito> findByInvoiceIdOrderByIssuedAtDesc(Long invoiceId);
}
