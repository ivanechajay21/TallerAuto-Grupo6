package com.sigtm.backend.service;

import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.*;
import com.sigtm.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Gestiona los precios de proveedor y las evaluaciones de desempeño.
 *
 * <p>Los precios se guardan como upsert por proveedor y producto y se dan de
 * baja de forma lógica para conservar el histórico. Las evaluaciones admiten
 * edición y eliminación física; toda escritura queda auditada.</p>
 */
@Service
@RequiredArgsConstructor
public class ProveedorAnaliticaService {
    private final PrecioProveedorRepository prices;
    private final EvaluacionProveedorRepository evaluations;
    private final ProveedorRepository suppliers;
    private final ProductoRepository products;
    private final AuditoriaService audit;

    @Transactional
    public PrecioProveedor guardarPrecio(Long supplierId, Long productId, PrecioProveedor data) {
        Proveedor supplier = suppliers.findById(supplierId).orElseThrow(() -> new ResourceNotFoundException("Proveedor no encontrado"));
        Producto product = products.findById(productId).orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado"));
        PrecioProveedor price = prices.findBySupplierIdAndProductId(supplierId, productId)
                .orElse(PrecioProveedor.builder().supplier(supplier).product(product).build());
        // Un precio dado de baja vuelve a quedar vigente al registrarlo de nuevo.
        boolean estabaInactivo = Boolean.FALSE.equals(price.getActive());
        price.setUnitPrice(data.getUnitPrice()); price.setMinimumQuantity(data.getMinimumQuantity());
        price.setLeadTimeDays(data.getLeadTimeDays()); price.setValidFrom(data.getValidFrom() == null ? LocalDate.now() : data.getValidFrom());
        price.setValidUntil(data.getValidUntil()); price.setActive(estabaInactivo || data.getActive() == null || data.getActive());
        price = prices.save(price); audit.registrar("UPDATE", "PRECIO_PROVEEDOR", price.getId(), "Precio de " + product.getCode()); return price;
    }

    /**
     * Da de baja lógica un precio de proveedor para un producto.
     *
     * <p>Se conserva la fila con {@code active = false} para no perder su
     * histórico; el registro deja de aparecer entre las ofertas vigentes.</p>
     *
     * @param supplierId proveedor de la oferta
     * @param productId  producto ofertado
     * @throws ResourceNotFoundException si no existe precio para esa pareja
     */
    @Transactional
    public void eliminarPrecio(Long supplierId, Long productId) {
        PrecioProveedor price = prices.findBySupplierIdAndProductId(supplierId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Precio no encontrado"));
        price.setActive(false);
        prices.save(price);
        audit.registrar("DELETE", "PRECIO_PROVEEDOR", price.getId(),
                "Precio desactivado para " + (price.getProduct() == null ? productId : price.getProduct().getCode()));
    }

    @Transactional(readOnly = true) public List<PrecioProveedor> ofertas(Long productId) { return prices.findByProductIdAndActiveTrueOrderByUnitPriceAsc(productId); }

    @Transactional public EvaluacionProveedor evaluar(Long supplierId, EvaluacionProveedor data) {
        data.setSupplier(suppliers.findById(supplierId).orElseThrow(() -> new ResourceNotFoundException("Proveedor no encontrado")));
        if (data.getEvaluationDate() == null) data.setEvaluationDate(LocalDate.now());
        EvaluacionProveedor saved = evaluations.save(data); audit.registrar("CREATE", "EVALUACION_PROVEEDOR", saved.getId(), "Evaluación de proveedor"); return saved;
    }

    /**
     * Actualiza una evaluación existente del proveedor indicado.
     *
     * <p>El proveedor de la evaluación no cambia: si el identificador no
     * pertenece a ese proveedor se responde 404. Los puntajes deben estar entre
     * 1 y 5 y la fecha de evaluación no puede ser nula.</p>
     *
     * @param supplierId proveedor al que debe pertenecer la evaluación
     * @param id         evaluación a actualizar
     * @param data       nuevos puntajes, fecha y comentarios
     * @return la evaluación persistida
     * @throws ResourceNotFoundException si el proveedor o la evaluación no existen
     * @throws IllegalArgumentException  si los puntajes o la fecha no son válidos
     */
    @Transactional
    public EvaluacionProveedor actualizarEvaluacion(Long supplierId, Long id, EvaluacionProveedor data) {
        suppliers.findById(supplierId).orElseThrow(() -> new ResourceNotFoundException("Proveedor no encontrado"));
        EvaluacionProveedor evaluation = evaluations.findByIdAndSupplierId(id, supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Evaluación no encontrada"));
        validarPuntajes(data);
        if (data.getEvaluationDate() == null) throw new IllegalArgumentException("La fecha de evaluación es obligatoria");
        evaluation.setEvaluationDate(data.getEvaluationDate());
        evaluation.setQualityScore(data.getQualityScore());
        evaluation.setDeliveryScore(data.getDeliveryScore());
        evaluation.setServiceScore(data.getServiceScore());
        evaluation.setNotes(data.getNotes());
        EvaluacionProveedor saved = evaluations.save(evaluation);
        audit.registrar("UPDATE", "EVALUACION_PROVEEDOR", saved.getId(), "Evaluación de proveedor actualizada");
        return saved;
    }

    /**
     * Elimina físicamente una evaluación del proveedor indicado.
     *
     * @param supplierId proveedor al que debe pertenecer la evaluación
     * @param id         evaluación a eliminar
     * @throws ResourceNotFoundException si la evaluación no existe para ese proveedor
     */
    @Transactional
    public void eliminarEvaluacion(Long supplierId, Long id) {
        EvaluacionProveedor evaluation = evaluations.findByIdAndSupplierId(id, supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Evaluación no encontrada"));
        evaluations.delete(evaluation);
        audit.registrar("DELETE", "EVALUACION_PROVEEDOR", id, "Evaluación de proveedor eliminada");
    }

    @Transactional(readOnly = true) public List<EvaluacionProveedor> evaluaciones(Long supplierId) { return evaluations.findBySupplierIdOrderByEvaluationDateDesc(supplierId); }

    /** Valida que los tres puntajes existan y estén en el rango 1-5. */
    private void validarPuntajes(EvaluacionProveedor data) {
        Integer[] scores = { data.getQualityScore(), data.getDeliveryScore(), data.getServiceScore() };
        for (Integer score : scores) {
            if (score == null || score < 1 || score > 5) {
                throw new IllegalArgumentException("Los puntajes deben estar entre 1 y 5");
            }
        }
    }
}
