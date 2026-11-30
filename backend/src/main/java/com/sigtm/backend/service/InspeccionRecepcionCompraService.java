package com.sigtm.backend.service;

import com.sigtm.backend.dto.ComprasResponses;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.DetalleRecepcionCompra;
import com.sigtm.backend.model.InspeccionRecepcionCompra;
import com.sigtm.backend.model.Producto;
import com.sigtm.backend.model.RecepcionCompra;
import com.sigtm.backend.repository.InspeccionRecepcionCompraRepository;
import com.sigtm.backend.repository.ProductoRepository;
import com.sigtm.backend.repository.RecepcionCompraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Registra y mantiene la inspección de una recepción de compra.
 *
 * <p>Valida cantidades y que el producto pertenezca a la recepción antes de
 * persistir. Las respuestas se mapean a DTOs dentro de la transacción. La
 * edición y el borrado son control de calidad: no modifican el stock.</p>
 */
@Service
@RequiredArgsConstructor
public class InspeccionRecepcionCompraService {

    private static final Set<String> RESULTADOS = Set.of("ACEPTADA", "OBSERVADA", "RECHAZADA");

    private final InspeccionRecepcionCompraRepository inspections;
    private final RecepcionCompraRepository receipts;
    private final ProductoRepository products;
    private final AuditoriaService audit;

    @Transactional
    public InspeccionRecepcionCompra registrar(Long receiptId, Long productId, InspeccionRecepcionCompra data) {
        RecepcionCompra receipt = receipts.findById(receiptId)
                .orElseThrow(() -> new ResourceNotFoundException("Recepción no encontrada"));
        Producto product = products.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado"));
        validarResultado(data.getResult());
        validarCantidades(data.getAcceptedQuantity(), data.getRejectedQuantity());
        if (data.getAcceptedQuantity() + data.getRejectedQuantity() < 1) {
            throw new IllegalArgumentException("Cantidad inspeccionada inválida");
        }
        int recibido = cantidadRecibida(receipt, productId);
        if (recibido == 0) {
            throw new IllegalArgumentException("El producto no pertenece a la recepción");
        }
        if (data.getAcceptedQuantity() + data.getRejectedQuantity() > recibido) {
            throw new IllegalArgumentException("La cantidad inspeccionada supera la recibida");
        }
        data.setReceipt(receipt);
        data.setProduct(product);
        data.setInspectedAt(LocalDateTime.now());
        InspeccionRecepcionCompra saved = inspections.save(data);
        audit.registrar("CREATE", "INSPECCION_RECEPCION_COMPRA", saved.getId(),
                "Inspección de " + product.getCode() + " en " + receipt.getReceiptNumber());
        return saved;
    }

    /**
     * Actualiza una inspección existente de la recepción indicada.
     *
     * <p>No cambia el producto ni la recepción de la inspección y tampoco toca
     * el stock: solo registra el resultado, las cantidades y las observaciones
     * del control de calidad. Si la inspección no pertenece a la recepción se
     * responde 404.</p>
     *
     * @param receiptId recepción a la que debe pertenecer la inspección
     * @param id        inspección a actualizar
     * @param data      nuevo resultado, cantidades y observaciones
     * @return la inspección persistida
     * @throws ResourceNotFoundException si la recepción o la inspección no existen
     * @throws IllegalArgumentException  si el resultado o las cantidades no son válidos
     */
    @Transactional
    public InspeccionRecepcionCompra actualizar(Long receiptId, Long id, InspeccionRecepcionCompra data) {
        RecepcionCompra receipt = receipts.findById(receiptId)
                .orElseThrow(() -> new ResourceNotFoundException("Recepción no encontrada"));
        InspeccionRecepcionCompra inspection = inspections.findByIdAndReceiptId(id, receiptId)
                .orElseThrow(() -> new ResourceNotFoundException("Inspección no encontrada"));
        validarResultado(data.getResult());
        validarCantidades(data.getAcceptedQuantity(), data.getRejectedQuantity());
        inspection.setResult(data.getResult());
        inspection.setAcceptedQuantity(data.getAcceptedQuantity());
        inspection.setRejectedQuantity(data.getRejectedQuantity());
        inspection.setObservations(data.getObservations());
        InspeccionRecepcionCompra saved = inspections.save(inspection);
        audit.registrar("UPDATE", "INSPECCION_RECEPCION_COMPRA", saved.getId(),
                "Inspección actualizada de " + receipt.getReceiptNumber());
        return saved;
    }

    /**
     * Elimina físicamente una inspección de la recepción indicada.
     *
     * @param receiptId recepción a la que debe pertenecer la inspección
     * @param id        inspección a eliminar
     * @throws ResourceNotFoundException si la inspección no existe para esa recepción
     */
    @Transactional
    public void eliminar(Long receiptId, Long id) {
        InspeccionRecepcionCompra inspection = inspections.findByIdAndReceiptId(id, receiptId)
                .orElseThrow(() -> new ResourceNotFoundException("Inspección no encontrada"));
        inspections.delete(inspection);
        audit.registrar("DELETE", "INSPECCION_RECEPCION_COMPRA", id, "Inspección de recepción eliminada");
    }

    @Transactional(readOnly = true)
    public List<InspeccionRecepcionCompra> listar(Long receiptId) {
        return inspections.findByReceiptIdOrderByInspectedAtDesc(receiptId);
    }

    @Transactional
    public ComprasResponses.InspeccionRecepcionCompraResponse registrarDto(Long receiptId, Long productId,
            InspeccionRecepcionCompra data) {
        return ComprasResponses.InspeccionRecepcionCompraResponse.from(registrar(receiptId, productId, data));
    }

    @Transactional
    public ComprasResponses.InspeccionRecepcionCompraResponse actualizarDto(Long receiptId, Long id,
            InspeccionRecepcionCompra data) {
        return ComprasResponses.InspeccionRecepcionCompraResponse.from(actualizar(receiptId, id, data));
    }

    @Transactional(readOnly = true)
    public List<ComprasResponses.InspeccionRecepcionCompraResponse> listarDto(Long receiptId) {
        return listar(receiptId).stream().map(ComprasResponses.InspeccionRecepcionCompraResponse::from).toList();
    }

    /** Valida que el resultado pertenezca al conjunto permitido. */
    private void validarResultado(String result) {
        if (result == null || !RESULTADOS.contains(result)) {
            throw new IllegalArgumentException("Resultado inválido");
        }
    }

    /** Valida que ambas cantidades existan y no sean negativas. */
    private void validarCantidades(Integer accepted, Integer rejected) {
        if (accepted == null || rejected == null || accepted < 0 || rejected < 0) {
            throw new IllegalArgumentException("Cantidad inspeccionada inválida");
        }
    }

    /** Suma las unidades recibidas del producto en la recepción. */
    private int cantidadRecibida(RecepcionCompra receipt, Long productId) {
        return receipt.getItems().stream()
                .filter(item -> item.getProduct() != null && productId.equals(item.getProduct().getId()))
                .mapToInt(DetalleRecepcionCompra::getQuantity)
                .sum();
    }
}
