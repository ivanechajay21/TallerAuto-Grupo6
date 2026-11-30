package com.sigtm.backend.service;

import com.sigtm.backend.dto.ActualizarPlanCompraRequest;
import com.sigtm.backend.dto.ComprasResponses;
import com.sigtm.backend.dto.CrearPlanCompraRequest;
import com.sigtm.backend.dto.RegistrarPronosticoDemandaRequest;
import com.sigtm.backend.exception.BusinessConflictException;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.*;
import com.sigtm.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

/**
 * Convierte previsiones mensuales de consumo en planes de compra revisables.
 * Un plan no mueve inventario ni emite una orden: al aprobarlo se genera una
 * solicitud interna que recorre el flujo existente de reposición y aprobación.
 */
@Service
@RequiredArgsConstructor
public class PlanificacionAbastecimientoService {
    private final PronosticoDemandaRepository forecasts;
    private final PlanCompraRepository plans;
    private final ProductoRepository products;
    private final SolicitudCompraRepository requests;
    private final AuditoriaService audit;

    @Transactional
    public PronosticoDemanda registrarPronostico(Long productId, RegistrarPronosticoDemandaRequest request) {
        validarPeriodo(request.period());
        Producto product = producto(productId);
        PronosticoDemanda forecast = forecasts.findByProductIdAndPeriod(productId, request.period())
                .orElseGet(() -> PronosticoDemanda.builder().product(product).period(request.period()).build());
        forecast.setForecastQuantity(request.forecastQuantity());
        forecast.setSafetyStock(request.safetyStock());
        forecast.setNotes(limpiar(request.notes()));
        forecast.setRegisteredAt(LocalDateTime.now());
        PronosticoDemanda saved = forecasts.save(forecast);
        audit.registrar("UPSERT", "PRONOSTICO_DEMANDA", saved.getId(), "Pronóstico " + saved.getPeriod() + " para " + product.getCode());
        return saved;
    }

    @Transactional
    public ComprasResponses.PronosticoDemandaResponse registrarPronosticoDto(Long productId,
            RegistrarPronosticoDemandaRequest request) {
        return ComprasResponses.PronosticoDemandaResponse.from(registrarPronostico(productId, request));
    }

    @Transactional(readOnly = true)
    public List<PronosticoDemanda> listarPronosticos(String period) {
        validarPeriodo(period);
        return forecasts.findByPeriodOrderByProductNameAsc(period);
    }

    @Transactional(readOnly = true)
    public List<ComprasResponses.PronosticoDemandaResponse> listarPronosticosDto(String period) {
        return listarPronosticos(period).stream().map(ComprasResponses.PronosticoDemandaResponse::from).toList();
    }

    /**
     * Elimina físicamente un pronóstico de demanda.
     *
     * <p>{@link PronosticoDemanda} no tiene columna {@code active}, por lo que
     * la baja es definitiva. Un plan ya generado conserva sus líneas y no se
     * ve afectado por el borrado del pronóstico que le dio origen.</p>
     *
     * @param id identificador del pronóstico
     * @throws ResourceNotFoundException si el pronóstico no existe
     */
    @Transactional
    public void eliminarPronostico(Long id) {
        PronosticoDemanda forecast = forecasts.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pronóstico de demanda no encontrado"));
        String period = forecast.getPeriod();
        Long productId = forecast.getProduct() == null ? null : forecast.getProduct().getId();
        forecasts.delete(forecast);
        audit.registrar("DELETE", "PRONOSTICO_DEMANDA", id,
                "Pronóstico " + period + (productId == null ? "" : " del producto " + productId) + " eliminado");
    }

    /** Genera un borrador calculando demanda prevista + seguridad - stock disponible. */
    @Transactional
    public PlanCompra generarDesdePronosticos(String period, String notes) {
        validarPeriodo(period);
        List<PronosticoDemanda> entries = forecasts.findByPeriodOrderByProductNameAsc(period);
        if (entries.isEmpty()) throw new IllegalArgumentException("No hay pronósticos para el período " + period);
        PlanCompra plan = nuevoPlan(period, notes);
        for (PronosticoDemanda entry : entries) {
            Producto product = entry.getProduct();
            int stock = valor(product.getCurrentStock());
            int requirement = Math.max(0, valor(entry.getForecastQuantity()) + valor(entry.getSafetyStock()) - stock);
            if (requirement > 0) agregarLinea(plan, product, requirement, stock, valor(entry.getForecastQuantity()));
        }
        if (plan.getItems().isEmpty()) throw new IllegalArgumentException("El inventario cubre todos los pronósticos del período");
        return guardarPlan(plan, "Plan generado desde pronósticos");
    }

    @Transactional
    public ComprasResponses.PlanCompraResponse generarDesdePronosticosDto(String period, String notes) {
        return ComprasResponses.PlanCompraResponse.from(generarDesdePronosticos(period, notes));
    }

    /** Permite al responsable crear un plan manual para necesidades no pronosticadas. */
    @Transactional
    public PlanCompra crearPlan(CrearPlanCompraRequest request) {
        validarPeriodo(request.period());
        PlanCompra plan = nuevoPlan(request.period(), request.notes());
        Set<Long> ids = new HashSet<>();
        for (CrearPlanCompraRequest.Item item : request.items()) {
            if (!ids.add(item.productId())) throw new IllegalArgumentException("Un producto no puede repetirse en el plan");
            Producto product = producto(item.productId());
            agregarLinea(plan, product, item.quantity(), valor(product.getCurrentStock()), 0);
        }
        return guardarPlan(plan, "Plan creado manualmente");
    }

    @Transactional
    public ComprasResponses.PlanCompraResponse crearPlanDto(CrearPlanCompraRequest request) {
        return ComprasResponses.PlanCompraResponse.from(crearPlan(request));
    }

    /**
     * Actualiza el período, las notas y las líneas de un plan en borrador.
     *
     * <p>Las líneas se reemplazan por completo: se eliminan mediante
     * {@code orphanRemoval} y se vuelven a crear con el stock actual del producto.
     * El pronóstico original se conserva cuando la línea mantiene el mismo
     * producto, de modo que la planificación no pierda contexto. El estado no
     * cambia (sigue en {@code BORRADOR}), por lo que el plan continúa disponible
     * para convertirse en solicitud.</p>
     *
     * @param id      identificador del plan
     * @param request nuevos datos del plan
     * @return el plan persistido con sus líneas recalculadas
     * @throws IllegalArgumentException si el plan no está en borrador, repite un
     *                                  producto o incluye un producto inactivo
     */
    @Transactional
    public PlanCompra actualizarPlan(Long id, ActualizarPlanCompraRequest request) {
        PlanCompra plan = plan(id);
        if (!"BORRADOR".equals(plan.getStatus())) {
            throw new IllegalArgumentException("Solo se puede editar un plan en estado BORRADOR; el plan "
                    + plan.getCode() + " está en estado " + plan.getStatus());
        }
        validarPeriodo(request.period());
        if (request.items() == null || request.items().isEmpty()) {
            throw new IllegalArgumentException("El plan debe incluir al menos una línea");
        }

        Map<Long, DetallePlanCompra> anteriores = new HashMap<>();
        for (DetallePlanCompra line : plan.getItems()) {
            anteriores.put(line.getProduct().getId(), line);
        }

        List<DetallePlanCompra> nuevasLineas = new ArrayList<>();
        Set<Long> ids = new HashSet<>();
        for (ActualizarPlanCompraRequest.Item item : request.items()) {
            if (item == null || item.productId() == null) {
                throw new IllegalArgumentException("Cada línea debe indicar un producto");
            }
            if (item.suggestedQuantity() == null || item.suggestedQuantity() < 1) {
                throw new IllegalArgumentException("La cantidad sugerida debe ser mayor a cero");
            }
            if (!ids.add(item.productId())) {
                throw new IllegalArgumentException("Un producto no puede repetirse en el plan");
            }
            Producto product = producto(item.productId());
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new IllegalArgumentException("El producto " + product.getCode()
                        + " está inactivo y no puede incluirse en el plan");
            }
            DetallePlanCompra anterior = anteriores.get(product.getId());
            nuevasLineas.add(DetallePlanCompra.builder()
                    .plan(plan)
                    .product(product)
                    .suggestedQuantity(item.suggestedQuantity())
                    .stockAtPlanning(valor(product.getCurrentStock()))
                    .forecastQuantity(anterior == null ? 0 : valor(anterior.getForecastQuantity()))
                    .build());
        }

        plan.getItems().clear();
        plan.getItems().addAll(nuevasLineas);
        plan.setPeriod(request.period());
        plan.setNotes(limpiar(request.notes()));
        PlanCompra saved = plans.saveAndFlush(plan);
        audit.registrar("UPDATE", "PLAN_COMPRA", saved.getId(),
                "Plan actualizado " + saved.getCode() + " con " + saved.getItems().size() + " línea(s)");
        return saved;
    }

    /** Variante DTO de {@link #actualizarPlan(Long, ActualizarPlanCompraRequest)}. */
    @Transactional
    public ComprasResponses.PlanCompraResponse actualizarPlanDto(Long id, ActualizarPlanCompraRequest request) {
        return ComprasResponses.PlanCompraResponse.from(actualizarPlan(id, request));
    }

    /**
     * Elimina físicamente un plan de compra que aún no generó una solicitud.
     *
     * <p>No se aplica baja lógica porque {@link PlanCompra} no tiene una columna
     * {@code active}; el borrado es seguro gracias a que las líneas se eliminan en
     * cascada ({@code orphanRemoval}). Antes de borrar se comprueba que el plan
     * siga en {@code BORRADOR} y que ninguna solicitud lo referencie en sus notas,
     * lo que cubre también una conversión previa aunque el estado se haya
     * modificado por error.</p>
     *
     * @param id identificador del plan
     * @throws BusinessConflictException si el plan ya fue convertido o tiene una
     *                                   solicitud asociada
     */
    @Transactional
    public void eliminarPlan(Long id) {
        PlanCompra plan = plan(id);
        if (!"BORRADOR".equals(plan.getStatus())) {
            throw new BusinessConflictException("Solo se puede eliminar un plan en estado BORRADOR; el plan "
                    + plan.getCode() + " está en estado " + plan.getStatus());
        }
        boolean tieneSolicitud = requests.findAllByOrderByRequestedAtDesc().stream()
                .anyMatch(request -> request.getNotes() != null && request.getNotes().contains(plan.getCode()));
        if (tieneSolicitud) {
            throw new BusinessConflictException("El plan " + plan.getCode()
                    + " ya tiene una solicitud de compra asociada y no puede eliminarse");
        }
        plans.delete(plan);
        audit.registrar("DELETE", "PLAN_COMPRA", plan.getId(),
                "Plan eliminado " + plan.getCode() + " (" + plan.getPeriod() + ")");
    }

    @Transactional(readOnly = true)
    public List<PlanCompra> listarPlanes() { return plans.findAllByOrderByCreatedAtDesc(); }

    @Transactional(readOnly = true)
    public List<ComprasResponses.PlanCompraResponse> listarPlanesDto() {
        return listarPlanes().stream().map(ComprasResponses.PlanCompraResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PlanCompra obtenerPlan(Long id) { return plan(id); }

    @Transactional(readOnly = true)
    public ComprasResponses.PlanCompraResponse obtenerPlanDto(Long id) {
        return ComprasResponses.PlanCompraResponse.from(obtenerPlan(id));
    }

    /** Envía el plan al flujo existente; no crea una orden de compra directamente. */
    @Transactional
    public SolicitudCompra convertirEnSolicitud(Long id) {
        PlanCompra plan = plan(id);
        if (!"BORRADOR".equals(plan.getStatus())) throw new IllegalArgumentException("Solo un plan en borrador puede convertirse en solicitud");
        SolicitudCompra request = SolicitudCompra.builder()
                .code("SC-PL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .requestedAt(LocalDateTime.now()).status("PENDIENTE")
                .notes("Generada desde " + plan.getCode() + (plan.getNotes() == null ? "" : ": " + plan.getNotes())).build();
        for (DetallePlanCompra line : plan.getItems()) {
            request.getItems().add(DetalleSolicitudCompra.builder().request(request).product(line.getProduct())
                    .quantity(line.getSuggestedQuantity()).build());
        }
        request = requests.save(request);
        plan.setStatus("CONVERTIDO");
        plans.save(plan);
        audit.registrar("CREATE", "SOLICITUD_COMPRA", request.getId(), "Solicitud generada desde " + plan.getCode());
        audit.registrar("UPDATE", "PLAN_COMPRA", plan.getId(), "Plan convertido en " + request.getCode());
        return request;
    }

    @Transactional
    public ComprasResponses.SolicitudCompraResponse convertirEnSolicitudDto(Long id) {
        return ComprasResponses.SolicitudCompraResponse.from(convertirEnSolicitud(id));
    }

    private PlanCompra nuevoPlan(String period, String notes) {
        return PlanCompra.builder().code("PC-" + period.replace("-", "") + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT))
                .period(period).status("BORRADOR").createdAt(LocalDateTime.now()).notes(limpiar(notes)).build();
    }
    private PlanCompra guardarPlan(PlanCompra plan, String detail) {
        PlanCompra saved = plans.save(plan);
        audit.registrar("CREATE", "PLAN_COMPRA", saved.getId(), detail + " " + saved.getCode());
        return saved;
    }
    private void agregarLinea(PlanCompra plan, Producto product, int quantity, int stock, int forecast) {
        plan.getItems().add(DetallePlanCompra.builder().plan(plan).product(product).suggestedQuantity(quantity)
                .stockAtPlanning(stock).forecastQuantity(forecast).build());
    }
    private Producto producto(Long id) { return products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + id)); }
    private PlanCompra plan(Long id) { return plans.findById(id).orElseThrow(() -> new ResourceNotFoundException("Plan de compra no encontrado")); }
    private void validarPeriodo(String period) { try { YearMonth.parse(period); } catch (Exception ex) { throw new IllegalArgumentException("El período debe tener formato AAAA-MM"); } }
    private int valor(Integer value) { return value == null ? 0 : value; }
    private String limpiar(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
