package com.sigtm.backend.service;

import com.sigtm.backend.dto.AjusteStockRequest;
import com.sigtm.backend.dto.ActualizarOrdenTrabajoRequest;
import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.*;
import com.sigtm.backend.repository.*;
import com.sigtm.backend.security.services.UserDetailsImpl;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Administra las órdenes de trabajo y sus ítems (servicios y repuestos).
 *
 * <p>La orden se crea con número correlativo {@code OT-000001} y estado {@code RECIBIDO},
 * descuenta el stock de los repuestos al agregar ítems y lo devuelve al eliminarlos o al
 * anular la orden. Su ciclo de vida sigue la máquina de estados
 * {@code RECIBIDO → EN_DIAGNOSTICO → DIAGNOSTICO_REALIZADO → PENDIENTE_APROBACION →
 * EN_REPARACION → LISTO_PARA_ENTREGA → FINALIZADO}, con pausa/reanudación y cierre por
 * {@code ANULADA} o por el estado heredado {@code ENTREGADO}. Los hitos relevantes notifican
 * a los roles de gerencia, recepción y administración, y todo cambio queda registrado en la
 * auditoría.</p>
 */
@Service
@RequiredArgsConstructor
public class OrdenTrabajoService {

    /** Estados en los que la orden ya no puede anularse. */
    private static final java.util.Set<String> ESTADOS_NO_ANULABLES =
            java.util.Set.of("FINALIZADO", "ENTREGADO", "ANULADA");

    /**
     * Estados canónicos de la orden de trabajo.
     *
     * <p>{@code ENTREGADO} se conserva como estado terminal heredado: no admite
     * transiciones nuevas, pero se trata como cerrado para el tablero y la facturación.</p>
     */
    private static final java.util.Set<String> ESTADOS_ORDEN = java.util.Set.of(
            "RECIBIDO", "EN_DIAGNOSTICO", "DIAGNOSTICO_REALIZADO", "PENDIENTE_APROBACION",
            "EN_REPARACION", "PAUSADO", "LISTO_PARA_ENTREGA", "FINALIZADO", "ENTREGADO", "ANULADA");

    /**
     * Matriz de transiciones permitidas de la orden.
     *
     * <p>Sigue el flujo de la UI: {@code RECIBIDO → EN_DIAGNOSTICO → DIAGNOSTICO_REALIZADO →
     * PENDIENTE_APROBACION → EN_REPARACION → LISTO_PARA_ENTREGA → FINALIZADO}, con pausa y
     * reanudación entre {@code EN_REPARACION} y {@code PAUSADO}. Los estados terminales
     * ({@code FINALIZADO}, {@code ENTREGADO} y {@code ANULADA}) no tienen salidas. La
     * anulación se resuelve por el endpoint dedicado (o delegando aquí a
     * {@link #anularOrdenTrabajo(Long)}).</p>
     */
    private static final Map<String, java.util.Set<String>> TRANSICIONES_ORDEN = Map.ofEntries(
            Map.entry("RECIBIDO", java.util.Set.of("EN_DIAGNOSTICO")),
            Map.entry("EN_DIAGNOSTICO", java.util.Set.of("DIAGNOSTICO_REALIZADO")),
            Map.entry("DIAGNOSTICO_REALIZADO", java.util.Set.of("PENDIENTE_APROBACION")),
            Map.entry("PENDIENTE_APROBACION", java.util.Set.of("EN_REPARACION")),
            Map.entry("EN_REPARACION", java.util.Set.of("LISTO_PARA_ENTREGA", "PAUSADO")),
            Map.entry("PAUSADO", java.util.Set.of("EN_REPARACION")),
            Map.entry("LISTO_PARA_ENTREGA", java.util.Set.of("FINALIZADO")),
            Map.entry("FINALIZADO", java.util.Set.of()),
            Map.entry("ENTREGADO", java.util.Set.of()),
            Map.entry("ANULADA", java.util.Set.of()));

    /**
     * Matriz de transiciones permitidas de un ítem.
     *
     * <p>El ítem nace en {@code PENDING}, pasa a {@code IN_PROGRESS}, puede volver a
     * {@code PENDING} (pausa/reversión de la UI) y termina en {@code COMPLETED}. Una vez
     * completado no admite más cambios.</p>
     */
    private static final Map<String, java.util.Set<String>> TRANSICIONES_ITEM = Map.of(
            "PENDING", java.util.Set.of("IN_PROGRESS"),
            "IN_PROGRESS", java.util.Set.of("PENDING", "COMPLETED"),
            "COMPLETED", java.util.Set.of());

    /** Estados de orden que bloquean por completo el detalle (ítems). */
    private static final java.util.Set<String> ESTADOS_DETALLE_BLOQUEADOS =
            java.util.Set.of("FINALIZADO", "ENTREGADO", "ANULADA");

    /**
     * Estados que se consideran cerrados para el tablero: finalizados, entregados
     * (estado heredado) y anulados.
     */
    private static final List<String> ESTADOS_CERRADOS = List.of("FINALIZADO", "ENTREGADO", "ANULADA");

    private final OrdenTrabajoRepository ordenTrabajoRepository;
    private final ClienteRepository clienteRepository;
    private final VehiculoRepository vehiculoRepository;
    private final CitaRepository citaRepository;
    private final ItemOrdenTrabajoRepository itemOrdenTrabajoRepository;
    private final ServicioCatalogoRepository servicioCatalogoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final NotificacionService notificacionService;
    private final AuditoriaService auditoriaService;
    private final ProductoService productoService;
    private final ProductoRepository productoRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final FacturaRepository facturaRepository;
    private final RecepcionVehiculoRepository recepcionVehiculoRepository;

    /**
     * Lista todas las órdenes de trabajo con sus ítems y el total calculado.
     *
     * <p>El importe total se obtiene sumando el precio por la cantidad de cada ítem.</p>
     *
     * @return la colección de órdenes en formato {@code Map}
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> obtenerTodas() {
        return ordenTrabajoRepository.findAll().stream().map(this::aRespuesta).toList();
    }

    /**
     * Consulta paginada del tablero, con filtros y ordenamiento en servidor.
     *
     * <p>El tablero activo excluye las órdenes finalizadas, entregadas y anuladas; el
     * historial las incluye exclusivamente. Los filtros por mecánico, sin mecánico o sin ítems
     * se resuelven con subconsultas para no duplicar órdenes.</p>
     *
     * @param page             página solicitada, base cero
     * @param size             tamaño de página, limitado a 100
     * @param tab              {@code activas} o {@code historial}
     * @param search           texto libre por OT, cliente, vehículo o mecánico
     * @param status           estado exacto; {@code TODAS} o vacío lo omiten
     * @param priority         prioridad exacta; {@code TODAS} o vacío la omiten
     * @param mechanicId       mecánico asignado a algún ítem
     * @param onlyUrgent       solo prioridad urgente
     * @param onlyUnassigned   solo órdenes sin mecánico
     * @param onlyNoItems      solo órdenes sin ítems
     * @param onlyStale        solo órdenes con 7 días o más en taller
     * @param sort             prioridad, antigua, reciente o total
     * @return página de órdenes y resumen global de indicadores
     */
    @Transactional(readOnly = true)
    public Map<String, Object> buscarPaginado(
            int page,
            int size,
            String tab,
            String search,
            String status,
            String priority,
            Long mechanicId,
            boolean onlyUrgent,
            boolean onlyUnassigned,
            boolean onlyNoItems,
            boolean onlyStale,
            String sort
    ) {
        int pageIndex = Math.max(0, page);
        int pageSize = Math.min(100, Math.max(1, size));
        String tabSeguro = "historial".equalsIgnoreCase(tab) ? "historial" : "activas";
        String texto = search == null ? null : search.trim().toLowerCase(Locale.ROOT);

        Specification<OrdenTrabajo> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(tabSeguro.equals("historial")
                    ? root.get("status").in(ESTADOS_CERRADOS)
                    : cb.not(root.get("status").in(ESTADOS_CERRADOS)));

            if (status != null && !status.isBlank() && !"TODAS".equalsIgnoreCase(status)) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null && !priority.isBlank() && !"TODAS".equalsIgnoreCase(priority)) {
                predicates.add(cb.equal(cb.upper(root.get("priority")), priority.toUpperCase(Locale.ROOT)));
            }
            if (texto != null && !texto.isBlank()) {
                Join<OrdenTrabajo, Cliente> cliente = root.join("customer", JoinType.LEFT);
                Join<OrdenTrabajo, Vehiculo> vehiculo = root.join("vehicle", JoinType.LEFT);
                String like = "%" + texto + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderNumber")), like),
                        cb.like(cb.lower(cliente.get("firstName")), like),
                        cb.like(cb.lower(cliente.get("lastName")), like),
                        cb.like(cb.lower(cliente.get("documentNumber")), like),
                        cb.like(cb.lower(vehiculo.get("plate")), like),
                        cb.like(cb.lower(vehiculo.get("brand")), like),
                        cb.like(cb.lower(vehiculo.get("model")), like)
                ));
            }
            if (onlyUrgent) {
                predicates.add(cb.equal(cb.upper(root.get("priority")), "URGENTE"));
            }
            if (mechanicId != null) {
                Subquery<Long> asignadas = query.subquery(Long.class);
                Root<ItemOrdenTrabajo> item = asignadas.from(ItemOrdenTrabajo.class);
                asignadas.select(item.get("id")).where(
                        cb.equal(item.get("workOrder"), root),
                        cb.equal(item.get("mechanic").get("id"), mechanicId)
                );
                predicates.add(cb.exists(asignadas));
            }
            if (onlyUnassigned) {
                Subquery<Long> asignadas = query.subquery(Long.class);
                Root<ItemOrdenTrabajo> item = asignadas.from(ItemOrdenTrabajo.class);
                asignadas.select(item.get("id")).where(
                        cb.equal(item.get("workOrder"), root),
                        cb.isNotNull(item.get("mechanic"))
                );
                predicates.add(cb.not(cb.exists(asignadas)));
            }
            if (onlyNoItems) {
                Subquery<Long> items = query.subquery(Long.class);
                Root<ItemOrdenTrabajo> item = items.from(ItemOrdenTrabajo.class);
                items.select(item.get("id")).where(cb.equal(item.get("workOrder"), root));
                predicates.add(cb.not(cb.exists(items)));
            }
            if (onlyStale) {
                predicates.add(cb.lessThanOrEqualTo(
                        root.get("receptionDate"), LocalDateTime.now().minusDays(7)));
            }
            query.distinct(true);
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        String ordenSolicitado = sort == null ? "prioridad" : sort.toLowerCase(Locale.ROOT);
        Page<OrdenTrabajo> resultado;
        if ("total".equals(ordenSolicitado)) {
            List<OrdenTrabajo> todos = new ArrayList<>(ordenTrabajoRepository.findAll(spec));
            todos.sort(Comparator.comparing(this::calcularTotal).reversed());
            int desde = Math.min(pageIndex * pageSize, todos.size());
            int hasta = Math.min(desde + pageSize, todos.size());
            resultado = new PageImpl<>(todos.subList(desde, hasta), PageRequest.of(pageIndex, pageSize), todos.size());
        } else if ("total".equals(ordenSolicitado) || "prioridad".equals(ordenSolicitado)) {
            List<OrdenTrabajo> todos = new ArrayList<>(ordenTrabajoRepository.findAll(spec));
            if ("total".equals(ordenSolicitado)) {
                todos.sort(Comparator.comparing(this::calcularTotal).reversed());
            } else {
                // PostgreSQL rechaza ORDER BY calculado cuando la consulta usa DISTINCT
                // (los filtros por ítems fuerzan el distinct). La prioridad se ordena
                // en memoria para conservar el orden funcional sin romper la consulta.
                todos.sort(Comparator
                        .comparingInt((OrdenTrabajo orden) -> rangoPrioridad(orden.getPriority()))
                        .thenComparing(OrdenTrabajo::getReceptionDate,
                                Comparator.nullsLast(Comparator.naturalOrder())));
            }
            int desde = Math.min(pageIndex * pageSize, todos.size());
            int hasta = Math.min(desde + pageSize, todos.size());
            resultado = new PageImpl<>(todos.subList(desde, hasta), PageRequest.of(pageIndex, pageSize), todos.size());
        } else {
            Sort orden = switch (ordenSolicitado) {
                case "antigua" -> Sort.by(Sort.Direction.ASC, "receptionDate");
                case "reciente" -> Sort.by(Sort.Direction.DESC, "receptionDate");
                default -> Sort.by(Sort.Direction.ASC, "receptionDate");
            };
            resultado = ordenTrabajoRepository.findAll(
                    spec, PageRequest.of(pageIndex, pageSize, orden));
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("content", resultado.getContent().stream().map(this::aRespuesta).toList());
        respuesta.put("page", resultado.getNumber() + 1);
        respuesta.put("size", resultado.getSize());
        respuesta.put("totalElements", resultado.getTotalElements());
        respuesta.put("totalPages", resultado.getTotalPages());
        respuesta.put("summary", resumen());
        return respuesta;
    }

    private Map<String, Object> resumen() {
        long total = ordenTrabajoRepository.count();
        long history = ordenTrabajoRepository.countByStatusIn(ESTADOS_CERRADOS);
        long active = Math.max(0, total - history);
        BigDecimal valor = itemOrdenTrabajoRepository.sumarValorActivo();

        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("total", total);
        resumen.put("active", active);
        resumen.put("history", history);
        resumen.put("urgent", ordenTrabajoRepository.countByStatusNotInAndPriorityIgnoreCase(ESTADOS_CERRADOS, "URGENTE"));
        resumen.put("ready", ordenTrabajoRepository.countByStatus("LISTO_PARA_ENTREGA"));
        resumen.put("estimatedValue", valor == null ? BigDecimal.ZERO : valor);
        return resumen;
    }

    private BigDecimal calcularTotal(OrdenTrabajo orden) {
        return (orden.getItems() == null ? List.<ItemOrdenTrabajo>of() : orden.getItems()).stream()
                .map(item -> item.getPrice() != null
                        ? item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity() != null ? item.getQuantity() : 1))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Peso de orden para la prioridad: urgente primero, luego alta y el resto.
     *
     * @param prioridad prioridad de la orden, posiblemente nula
     * @return 0 para urgente, 1 para alta y 2 para cualquier otra
     */
    private int rangoPrioridad(String prioridad) {
        if (prioridad == null) {
            return 2;
        }
        return switch (prioridad.trim().toUpperCase(Locale.ROOT)) {
            case "URGENTE" -> 0;
            case "ALTA" -> 1;
            default -> 2;
        };
    }

    /**
     * Obtiene una orden de trabajo con el detalle de sus ítems.
     *
     * @param id identificador de la orden
     * @return la orden solicitada en formato {@code Map}
     * @throws ResourceNotFoundException si la orden no existe
     */
    @Transactional(readOnly = true)
    public Map<String, Object> obtenerPorId(Long id) {
        return aRespuesta(obtenerEntidadPorId(id));
    }

    /**
     * Comprueba si un mecánico tiene algún trabajo asignado dentro de una orden.
     *
     * <p>Sirve para aplicar autorización a nivel de recurso cuando el usuario
     * únicamente tiene el permiso {@code MI_TRABAJO:VER}.</p>
     *
     * @param orderId   identificador de la orden
     * @param mechanicId identificador del mecánico
     * @return {@code true} si la orden contiene al menos un ítem asignado al mecánico
     */
    @Transactional(readOnly = true)
    public boolean puedeVerOrden(Long orderId, Long mechanicId) {
        return orderId != null && mechanicId != null
                && itemOrdenTrabajoRepository.existsByWorkOrderIdAndMechanicId(orderId, mechanicId);
    }

    /**
     * Lista las órdenes de trabajo que se encuentran en un estado concreto.
     *
     * @param status estado por el que filtrar
     * @return las órdenes en ese estado en formato {@code Map}
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> obtenerPorEstado(String status) {
        return ordenTrabajoRepository.findByStatus(status).stream().map(this::aRespuesta).toList();
    }

    /** Normaliza la prioridad (p. ej. "Normal" -> "NORMAL") y evita valores inválidos. */
    private String normalizarPrioridad(String priority) {
        if (priority == null || priority.isBlank()) return "NORMAL";
        return priority.trim().toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * Registra una nueva orden de trabajo para un cliente y su vehículo.
     *
     * <p>Si se indica una cita, la orden queda vinculada a ella y la cita pasa a estado
     * {@code IN_PROCESS}. La orden recibe el número correlativo {@code OT-000001}, el
     * estado inicial {@code RECIBIDO} y una prioridad normalizada. Se notifica a los
     * roles de gerencia, administración y recepción, y se deja traza en la auditoría. Si
     * el cliente, el vehículo o la cita no existen se lanza
     * {@code ResourceNotFoundException}.</p>
     *
     * @param customerId    identificador del cliente
     * @param vehicleId     identificador del vehículo
     * @param appointmentId identificador de la cita de origen; puede ser {@code null}
     * @param workOrder     datos de la orden a registrar
     * @return la orden creada en formato {@code Map}
     * @throws ResourceNotFoundException si el cliente, el vehículo o la cita no existen
     */
    @Transactional
    public Map<String, Object> crearOrdenTrabajo(Long customerId, Long vehicleId, Long appointmentId, OrdenTrabajo workOrder) {
        Cliente customer = clienteRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));
        Vehiculo vehicle = vehiculoRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado"));

        workOrder.setCustomer(customer);
        workOrder.setVehicle(vehicle);

        Cita citaOrigen = null;
        if (appointmentId != null) {
            Cita cita = citaRepository.findById(appointmentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));
            if (cita.getCustomer() == null || !cita.getCustomer().getId().equals(customerId)
                    || cita.getVehicle() == null || !cita.getVehicle().getId().equals(vehicleId)) {
                throw new IllegalArgumentException(
                        "La cita no corresponde al cliente y vehículo indicados");
            }
            if (!java.util.Set.of("PENDING", "CONFIRMED").contains(cita.getStatus())) {
                throw new IllegalArgumentException(
                        "Solo se puede generar una orden desde una cita pendiente o confirmada");
            }
            if (ordenTrabajoRepository.existsByAppointmentId(appointmentId)) {
                throw new DuplicateResourceException(
                        "La cita ya tiene una orden de trabajo asociada");
            }
            workOrder.setAppointment(cita);
            workOrder.setMechanic(cita.getMechanic());
            // Update cita status automatically when a work order is created
            cita.setStatus("IN_PROCESS");
            citaRepository.save(cita);
            citaOrigen = cita;
        }

        // Generate a unique, sequential order number (OT-000001)
        workOrder.setOrderNumber(codeGeneratorService.nextCode("OT"));
        workOrder.setStatus("RECIBIDO");
        workOrder.setPriority(normalizarPrioridad(workOrder.getPriority()));

        OrdenTrabajo guardada = ordenTrabajoRepository.save(workOrder);

        // La cita define el servicio solicitado y, opcionalmente, el mecánico. Al
        // generar la orden se crea la línea de trabajo para que el técnico la vea
        // en "Mi trabajo" sin tener que volver a asignarla manualmente.
        if (citaOrigen != null && citaOrigen.getMechanic() != null
                && citaOrigen.getRequestedService() != null
                && !citaOrigen.getRequestedService().isBlank()) {
            ItemOrdenTrabajo itemCita = ItemOrdenTrabajo.builder()
                    .workOrder(guardada)
                    .description(citaOrigen.getRequestedService().trim())
                    .quantity(1)
                    .price(BigDecimal.ZERO)
                    .status("PENDING")
                    .mechanic(citaOrigen.getMechanic())
                    .build();
            if (guardada.getItems() == null) {
                guardada.setItems(new ArrayList<>());
            }
            guardada.getItems().add(itemCita);
            guardada = ordenTrabajoRepository.save(guardada);
            notificacionService.crear(
                    citaOrigen.getMechanic().getId(),
                    "ORDENES",
                    "Trabajo asignado",
                    "Se te asignó '" + itemCita.getDescription() + "' de la orden " + guardada.getOrderNumber(),
                    "/mi-trabajo");
            auditoriaService.registrar("CREATE", "ITEM_ORDEN", itemCita.getId(),
                    "Ítem generado desde la cita " + citaOrigen.getId()
                            + " para la orden " + guardada.getOrderNumber());
        }

        notificacionService.notificarRol(
                List.of("ROLE_MANAGER", "ROLE_ADMIN", "ROLE_RECEPTIONIST"),
                "ORDENES",
                "Nueva orden de trabajo",
                "Se registró la orden " + guardada.getOrderNumber() + " para el vehículo " + vehicle.getPlate(),
                "/ordenes-trabajo");

        auditoriaService.registrar("CREATE", "ORDEN_TRABAJO", guardada.getId(),
                "Registro de la orden " + guardada.getOrderNumber() + " para el vehículo " + vehicle.getPlate());

        return aRespuesta(guardada);
    }

    /**
     * Actualiza los campos descriptivos de una orden de trabajo.
     *
     * <p>Solo se sobrescriben los campos informados en la petición; la prioridad se
     * normaliza a mayúsculas. El cambio se registra en la auditoría.</p>
     *
     * @param id      identificador de la orden
     * @param request campos a actualizar
     * @return la orden actualizada en formato {@code Map}
     * @throws ResourceNotFoundException si la orden no existe
     */
    @Transactional
    public Map<String, Object> actualizarCamposOrden(Long id, ActualizarOrdenTrabajoRequest request) {
        OrdenTrabajo workOrder = obtenerEntidadPorId(id);

        if (request.currentMileage() != null) workOrder.setCurrentMileage(request.currentMileage());
        if (request.fuelLevel() != null) workOrder.setFuelLevel(request.fuelLevel());
        if (request.customerSymptoms() != null) workOrder.setCustomerSymptoms(request.customerSymptoms());
        if (request.technicalDiagnosis() != null) workOrder.setTechnicalDiagnosis(request.technicalDiagnosis());
        if (request.priority() != null) workOrder.setPriority(normalizarPrioridad(request.priority()));
        if (request.visualDamages() != null) workOrder.setVisualDamages(request.visualDamages());

        OrdenTrabajo guardada = ordenTrabajoRepository.save(workOrder);
        auditoriaService.registrar("UPDATE", "ORDEN_TRABAJO", guardada.getId(),
                "Actualización de datos de la orden " + guardada.getOrderNumber());
        return aRespuesta(guardada);
    }

    /**
     * Cambia el estado de una orden de trabajo respetando la máquina de estados.
     *
     * <p>El estado se normaliza a mayúsculas y debe pertenecer al flujo canónico:
     * {@code RECIBIDO → EN_DIAGNOSTICO → DIAGNOSTICO_REALIZADO → PENDIENTE_APROBACION →
     * EN_REPARACION → LISTO_PARA_ENTREGA → FINALIZADO}, con pausa/reanudación entre
     * {@code EN_REPARACION} y {@code PAUSADO}. {@code FINALIZADO}, {@code ENTREGADO}
     * (heredado) y {@code ANULADA} son terminales. Cualquier otra transición se rechaza
     * con {@link IllegalArgumentException} (400) y un mensaje funcional.</p>
     *
     * <p>Repetir el estado actual es idempotente y no vuelve a auditar ni notificar. Enviar
     * {@code ANULADA} delega en {@link #anularOrdenTrabajo(Long)} para conservar la
     * devolución de stock y la liberación de recepción/cita. Al quedar en
     * {@code FINALIZADO} o {@code ENTREGADO} la recepción enlazada se marca como
     * {@code ENTREGADO} (sincronización Recepción ↔ Orden). El cambio se registra en la
     * auditoría con la acción {@code STATUS}; {@code FINALIZADO} y
     * {@code LISTO_PARA_ENTREGA} notifican a recepción, gerencia y administración.</p>
     *
     * @param id     identificador de la orden
     * @param status nuevo estado de la orden
     * @return la orden actualizada en formato {@code Map}
     * @throws ResourceNotFoundException si la orden no existe
     * @throws IllegalArgumentException  si el estado es desconocido o la transición no está permitida
     */
    @Transactional
    public Map<String, Object> actualizarEstado(Long id, String status) {
        String nuevo = normalizarEstado(status, "El estado de la orden es obligatorio");

        // La anulación conserva sus reglas de negocio (stock, factura, recepción y cita).
        if ("ANULADA".equals(nuevo)) {
            return anularOrdenTrabajo(id);
        }

        OrdenTrabajo workOrder = obtenerEntidadPorId(id);
        String anterior = normalizarEstado(workOrder.getStatus(), "");

        if (!ESTADOS_ORDEN.contains(nuevo)) {
            throw new IllegalArgumentException("Estado de orden no reconocido: '" + status
                    + "'. Estados válidos: " + String.join(", ", ESTADOS_ORDEN));
        }
        if (nuevo.equals(anterior)) {
            // Reconciliación tolerante de datos heredados: si la orden ya está cerrada,
            // aseguramos que su recepción quede entregada sin volver a auditar la orden.
            if ("FINALIZADO".equals(nuevo) || "ENTREGADO".equals(nuevo)) {
                sincronizarRecepcionEntregada(workOrder);
                sincronizarCitaCompletada(workOrder);
            }
            return aRespuesta(workOrder);
        }

        java.util.Set<String> permitidos = TRANSICIONES_ORDEN.getOrDefault(anterior, java.util.Set.of());
        if (!permitidos.contains(nuevo)) {
            throw new IllegalArgumentException("No se puede pasar la orden " + workOrder.getOrderNumber()
                    + " de '" + anterior + "' a '" + nuevo + "'. Transiciones permitidas desde '"
                    + anterior + "': "
                    + (permitidos.isEmpty() ? "ninguna (estado terminal)" : String.join(", ", permitidos)));
        }

        workOrder.setStatus(nuevo);
        OrdenTrabajo guardada = ordenTrabajoRepository.save(workOrder);

        auditoriaService.registrar("STATUS", "ORDEN_TRABAJO", guardada.getId(),
                "Orden " + guardada.getOrderNumber() + " pasó de " + anterior + " a " + nuevo);

        if ("FINALIZADO".equals(nuevo) || "LISTO_PARA_ENTREGA".equals(nuevo)) {
            notificacionService.notificarRol(
                    List.of("ROLE_RECEPTIONIST", "ROLE_MANAGER", "ROLE_ADMIN"),
                    "ORDENES",
                    "Vehículo listo",
                    "La orden " + guardada.getOrderNumber() + " quedó en estado '" + nuevo + "'. Vehículo listo para entrega.",
                    "/ordenes-trabajo");
        }

        if ("FINALIZADO".equals(nuevo) || "ENTREGADO".equals(nuevo)) {
            sincronizarRecepcionEntregada(guardada);
            sincronizarCitaCompletada(guardada);
        }

        return aRespuesta(guardada);
    }

    /**
     * Normaliza un estado a mayúsculas y sin espacios; si llega vacío usa el mensaje
     * indicado (o cadena vacía para estados legados ausentes).
     */
    private String normalizarEstado(String status, String mensajeSiVacio) {
        if (status == null || status.isBlank()) {
            if (mensajeSiVacio == null || mensajeSiVacio.isBlank()) {
                return "";
            }
            throw new IllegalArgumentException(mensajeSiVacio);
        }
        return status.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Marca como {@code ENTREGADO} la recepción enlazada a una orden cerrada.
     *
     * <p>La auditoría se registra una sola vez: si la recepción ya estaba entregada no se
     * vuelve a guardar ni auditar. Si la orden no proviene de una recepción no se hace nada.</p>
     *
     * @param orden orden que acaba de quedar {@code FINALIZADO} o {@code ENTREGADO}
     */
    private void sincronizarRecepcionEntregada(OrdenTrabajo orden) {
        recepcionVehiculoRepository.findByWorkOrderId(orden.getId()).ifPresent(recepcion -> {
            if ("ENTREGADO".equalsIgnoreCase(recepcion.getStatus())) {
                return;
            }
            recepcion.setStatus("ENTREGADO");
            recepcionVehiculoRepository.save(recepcion);
            auditoriaService.registrar("STATUS", "RECEPCION", recepcion.getId(),
                    "Entrega sincronizada de la recepción " + recepcion.getCode()
                            + " al cerrar la orden " + orden.getOrderNumber());
        });
    }

    /**
     * Marca como {@code COMPLETED} la cita asociada cuando la orden se finaliza o entrega.
     * Así la cita deja de figurar como activa y pasa al historial de la agenda.
     *
     * @param orden orden que acaba de cerrarse
     */
    private void sincronizarCitaCompletada(OrdenTrabajo orden) {
        Cita cita = orden.getAppointment();
        if (cita == null) {
            return;
        }
        String estado = cita.getStatus() == null ? "" : cita.getStatus().trim().toUpperCase(Locale.ROOT);
        if ("COMPLETED".equals(estado) || "CANCELLED".equals(estado) || "NO_SHOW".equals(estado)) {
            return;
        }
        cita.setStatus("COMPLETED");
        citaRepository.save(cita);
        auditoriaService.registrar("STATUS", "CITA", cita.getId(),
                "Cita completada al cerrar la orden " + orden.getOrderNumber());
    }

    /**
     * Anula una orden de trabajo devolviendo al inventario los repuestos consumidos.
     *
     * <p>Reglas de negocio:</p>
     * <ul>
     *   <li>No se anulan órdenes {@code FINALIZADO}, {@code ENTREGADO} ni ya {@code ANULADA}.</li>
     *   <li>No se anula una orden con factura emitida, para no descuadrar la facturación.</li>
     *   <li>El stock de cada ítem con producto se devuelve con bloqueo pesimista y se registra
     *       un movimiento de inventario {@code IN} con la referencia {@code Anulación <OT>}.</li>
     *   <li>La recepción enlazada se desvincula y vuelve a {@code RECIBIDO}; la cita de origen,
     *       si existe, se desvincula y vuelve a {@code CONFIRMED} para poder generar una nueva
     *       orden desde ella.</li>
     * </ul>
     *
     * <p>La orden queda en estado {@code ANULADA} y la operación se registra en la auditoría,
     * notificando a recepción, gerencia y administración.</p>
     *
     * @param id identificador de la orden
     * @return la orden anulada en formato {@code Map}
     * @throws ResourceNotFoundException si la orden (o un producto de sus ítems) no existe
     * @throws IllegalArgumentException si la orden está en un estado que no permite anularse
     * @throws DuplicateResourceException si la orden ya tiene una factura emitida
     */
    @Transactional
    public Map<String, Object> anularOrdenTrabajo(Long id) {
        OrdenTrabajo workOrder = obtenerEntidadPorId(id);
        String estadoAnterior = workOrder.getStatus();

        if (estadoAnterior != null && ESTADOS_NO_ANULABLES.contains(estadoAnterior.toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException(
                    "La orden " + workOrder.getOrderNumber() + " no se puede anular porque está en estado '"
                            + estadoAnterior + "'");
        }

        if (facturaRepository.findByWorkOrderId(id).isPresent()) {
            throw new DuplicateResourceException(
                    "La orden " + workOrder.getOrderNumber()
                            + " ya tiene una factura emitida; anule primero la facturación");
        }

        String referencia = "Anulación " + workOrder.getOrderNumber();
        List<String> devoluciones = new ArrayList<>();
        Usuario usuario = null;
        List<ItemOrdenTrabajo> items = workOrder.getItems() != null ? workOrder.getItems() : List.of();
        for (ItemOrdenTrabajo item : items) {
            Producto productoItem = item.getProduct();
            if (productoItem == null) {
                // Servicios o conceptos sin repuesto: no tocan inventario.
                continue;
            }
            int cantidad = item.getQuantity() != null ? item.getQuantity() : 0;
            if (cantidad <= 0) {
                continue;
            }
            if (usuario == null) {
                usuario = usuarioActual();
                if (usuario == null) {
                    throw new IllegalStateException(
                            "No se pudo identificar al usuario autenticado para anular la orden");
                }
            }
            Producto producto = productoRepository.findWithLockingById(productoItem.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado"));
            int stockActual = producto.getCurrentStock() != null ? producto.getCurrentStock() : 0;
            producto.setCurrentStock(stockActual + cantidad);
            productoRepository.save(producto);

            movimientoInventarioRepository.save(MovimientoInventario.builder()
                    .product(producto)
                    .type("IN")
                    .quantity(cantidad)
                    .unitPrice(producto.getPurchasePrice() != null ? producto.getPurchasePrice() : BigDecimal.ZERO)
                    .reference(referencia)
                    .user(usuario)
                    .transactionDate(LocalDateTime.now())
                    .build());
            devoluciones.add(cantidad + " × " + producto.getName());
        }

        // La cita de origen se libera para que pueda generar una nueva orden.
        if (workOrder.getAppointment() != null) {
            Cita cita = workOrder.getAppointment();
            cita.setStatus("CONFIRMED");
            citaRepository.save(cita);
            workOrder.setAppointment(null);
        }

        // La recepción deja de apuntar a la orden y vuelve a estar disponible.
        recepcionVehiculoRepository.findByWorkOrderId(id).ifPresent(recepcion -> {
            recepcion.setWorkOrder(null);
            recepcion.setStatus("RECIBIDO");
            recepcionVehiculoRepository.save(recepcion);
        });

        workOrder.setStatus("ANULADA");
        OrdenTrabajo guardada = ordenTrabajoRepository.save(workOrder);

        String detalle = "Anulación de la orden " + guardada.getOrderNumber()
                + " (estado anterior: " + estadoAnterior + ")"
                + (devoluciones.isEmpty() ? "" : "; stock devuelto: " + String.join(", ", devoluciones));
        auditoriaService.registrar("UPDATE", "ORDEN_TRABAJO", guardada.getId(), detalle);

        notificacionService.notificarRol(
                List.of("ROLE_RECEPTIONIST", "ROLE_MANAGER", "ROLE_ADMIN"),
                "ORDENES",
                "Orden de trabajo anulada",
                "La orden " + guardada.getOrderNumber() + " fue anulada y el stock de sus repuestos se devolvió al inventario.",
                "/ordenes-trabajo");

        return aRespuesta(guardada);
    }

    /**
     * Agrega un ítem (servicio o repuesto) a una orden de trabajo.
     *
     * <p>Debe indicarse un servicio o un producto, nunca ambos, y la cantidad debe ser
     * mayor que cero. Si es un repuesto se descuenta su stock y, si tiene mecánico
     * asignado, se le notifica. El ítem nace en estado {@code PENDING} y todo queda
     * registrado en la auditoría. No se permite agregar ítems a una orden
     * {@code FINALIZADO}, {@code ENTREGADO} o {@code ANULADA} (400) ni a una orden con
     * factura emitida (409). Los errores de stock, la inactividad del producto o la
     * no existencia de la orden, el servicio o el mecánico interrumpen la transacción.</p>
     *
     * @param workOrderId      identificador de la orden
     * @param serviceCatalogId identificador del servicio del catálogo; puede ser {@code null}
     * @param productId        identificador del repuesto; puede ser {@code null}
     * @param mechanicId       identificador del mecánico asignado; puede ser {@code null}
     * @param item             datos del ítem a agregar
     * @return el ítem creado en formato {@code Map}
     * @throws IllegalArgumentException si se envían servicio y producto a la vez, la cantidad
     *                                  no es válida, el producto está inactivo o la orden está cerrada
     * @throws DuplicateResourceException si la orden ya tiene una factura emitida
     * @throws ResourceNotFoundException si la orden, el servicio o el mecánico no existen
     */
    @Transactional
    public Map<String, Object> agregarItem(Long workOrderId, Long serviceCatalogId, Long productId,
            Long mechanicId, ItemOrdenTrabajo item) {
        OrdenTrabajo workOrder = obtenerEntidadPorId(workOrderId);
        validarDetalleModificable(workOrder, "agregar ítems a");

        if (serviceCatalogId != null && productId != null) {
            throw new IllegalArgumentException("Selecciona un servicio o un producto, no ambos");
        }
        if (item.getQuantity() == null || item.getQuantity() < 1) {
            throw new IllegalArgumentException("La cantidad debe ser mayor a 0");
        }

        ServicioCatalogo servicio = null;
        if (serviceCatalogId != null) {
            servicio = servicioCatalogoRepository.findById(serviceCatalogId)
                    .orElseThrow(() -> new ResourceNotFoundException("Servicio no encontrado"));
            item.setPrice(servicio.getDefaultPrice()); // Default price if not overridden
        }

        Producto product = null;
        if (productId != null) {
            product = productoService.obtenerPorId(productId);
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new IllegalArgumentException("El producto «" + product.getName() + "» está inactivo");
            }
            if (item.getPrice() == null) {
                item.setPrice(product.getSalePrice()); // Precio por defecto = precio de venta
            }
        }
        if (item.getPrice() == null) {
            item.setPrice(BigDecimal.ZERO);
        }

        Usuario mechanic = null;
        if (mechanicId != null) {
            mechanic = usuarioRepository.findById(mechanicId)
                    .orElseThrow(() -> new ResourceNotFoundException("Mecánico no encontrado"));
        } else if (workOrder.getMechanic() != null) {
            // Sin asignación explícita, el ítem hereda el técnico de la orden/cita.
            mechanic = workOrder.getMechanic();
        }

        // Descontar stock ANTES de guardar; si algo falla la transacción revierte ambas operaciones.
        if (product != null) {
            productoService.aplicarCambioStock(product.getId(),
                    new AjusteStockRequest(item.getQuantity(), "OUT", "OT-" + workOrder.getOrderNumber()));
        }

        item.setWorkOrder(workOrder);
        item.setServiceCatalog(servicio);
        item.setProduct(product);
        item.setMechanic(mechanic);
        item.setStatus("PENDING");

        ItemOrdenTrabajo guardada = itemOrdenTrabajoRepository.save(item);

        if (mechanic != null) {
            notificacionService.crear(
                    mechanic.getId(),
                    "ORDENES",
                    "Trabajo asignado",
                    "Se te asignó el trabajo '" + item.getDescription() + "' de la orden " + workOrder.getOrderNumber(),
                    "/mi-trabajo");
        }

        auditoriaService.registrar("CREATE", "ITEM_ORDEN", guardada.getId(),
                "Item agregado a la orden " + workOrder.getOrderNumber() + ": " + guardada.getDescription()
                        + " (cant. " + guardada.getQuantity() + ", S/ " + guardada.getPrice() + ")");

        return aRespuestaItem(guardada);
    }

    /**
     * Actualiza un ítem existente de una orden de trabajo.
     *
     * <p>Debe indicarse un servicio o un producto, nunca ambos, y la cantidad resultante
     * debe ser mayor que cero. El stock del inventario se reajusta según el cambio de
     * producto o cantidad, revirtiéndose por completo si algo falla. No se permite
     * actualizar el detalle de una orden {@code FINALIZADO}, {@code ENTREGADO} o
     * {@code ANULADA} (400) ni de una orden con factura emitida (409). El cambio se
     * registra en la auditoría.</p>
     *
     * @param itemId           identificador del ítem
     * @param serviceCatalogId identificador del servicio del catálogo; puede ser {@code null}
     * @param productId        identificador del repuesto; puede ser {@code null}
     * @param mechanicId       identificador del mecánico asignado; puede ser {@code null}
     * @param item             nuevos datos del ítem
     * @return el ítem actualizado en formato {@code Map}
     * @throws IllegalArgumentException si se envían servicio y producto a la vez, la cantidad
     *                                  no es válida, el producto está inactivo o la orden está cerrada
     * @throws DuplicateResourceException si la orden ya tiene una factura emitida
     * @throws ResourceNotFoundException si el ítem, el servicio o el mecánico no existen
     */
    @Transactional
    public Map<String, Object> actualizarItem(Long itemId, Long serviceCatalogId, Long productId,
            Long mechanicId, ItemOrdenTrabajo item) {
        ItemOrdenTrabajo existente = itemOrdenTrabajoRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Item no encontrado"));
        validarDetalleModificable(existente.getWorkOrder(), "actualizar");

        if (serviceCatalogId != null && productId != null) {
            throw new IllegalArgumentException("Selecciona un servicio o un producto, no ambos");
        }

        Producto nuevoProducto = null;
        if (productId != null) {
            nuevoProducto = productoService.obtenerPorId(productId);
            if (!Boolean.TRUE.equals(nuevoProducto.getActive())) {
                throw new IllegalArgumentException("El producto «" + nuevoProducto.getName() + "» está inactivo");
            }
        }

        int cantidadAnterior = existente.getQuantity() != null ? existente.getQuantity() : 1;
        int nuevaCantidad = item.getQuantity() != null ? item.getQuantity() : cantidadAnterior;
        if (nuevaCantidad < 1) {
            throw new IllegalArgumentException("La cantidad debe ser mayor a 0");
        }

        // Ajustar stock según el cambio de producto/cantidad (se revierte todo si algo falla).
        Producto productoAnterior = existente.getProduct();
        Long idProductoAnterior = productoAnterior != null ? productoAnterior.getId() : null;
        Long idNuevoProducto = nuevoProducto != null ? nuevoProducto.getId() : null;
        String referencia = "OT-" + (existente.getWorkOrder() != null ? existente.getWorkOrder().getOrderNumber() : "?");

        if (idProductoAnterior != null && !idProductoAnterior.equals(idNuevoProducto)) {
            // Se retiró el producto anterior: devolver su stock.
            productoService.aplicarCambioStock(idProductoAnterior, new AjusteStockRequest(cantidadAnterior, "IN", referencia));
        }
        if (nuevoProducto != null) {
            int delta = nuevaCantidad - (idProductoAnterior != null && idProductoAnterior.equals(idNuevoProducto) ? cantidadAnterior : 0);
            if (delta > 0) {
                productoService.aplicarCambioStock(idNuevoProducto, new AjusteStockRequest(delta, "OUT", referencia));
            } else if (delta < 0) {
                productoService.aplicarCambioStock(idNuevoProducto, new AjusteStockRequest(-delta, "IN", referencia));
            }
        }

        if (item.getDescription() != null && !item.getDescription().isBlank()) {
            existente.setDescription(item.getDescription());
        }
        if (nuevoProducto != null) {
            existente.setPrice(item.getPrice() != null ? item.getPrice() : nuevoProducto.getSalePrice());
        } else if (item.getPrice() != null) {
            existente.setPrice(item.getPrice());
        }
        existente.setQuantity(nuevaCantidad);
        if (item.getObservations() != null) {
            existente.setObservations(item.getObservations());
        }

        ServicioCatalogo servicio = null;
        if (serviceCatalogId != null) {
            servicio = servicioCatalogoRepository.findById(serviceCatalogId)
                    .orElseThrow(() -> new ResourceNotFoundException("Servicio no encontrado"));
            existente.setPrice(servicio.getDefaultPrice());
        }
        existente.setServiceCatalog(servicio);
        existente.setProduct(nuevoProducto);

        Usuario mechanic = null;
        if (mechanicId != null) {
            mechanic = usuarioRepository.findById(mechanicId)
                    .orElseThrow(() -> new ResourceNotFoundException("Mecánico no encontrado"));
        }
        if (mechanicId != null) {
            existente.setMechanic(mechanic);
        }

        ItemOrdenTrabajo guardada = itemOrdenTrabajoRepository.save(existente);
        auditoriaService.registrar("UPDATE", "ITEM_ORDEN", guardada.getId(),
                "Item de la orden " + (guardada.getWorkOrder() != null ? guardada.getWorkOrder().getOrderNumber() : "?")
                        + " actualizado: " + guardada.getDescription());
        return aRespuestaItem(guardada);
    }

    /**
     * Elimina un ítem de una orden de trabajo.
     *
     * <p>Si el ítem es un repuesto, su cantidad se devuelve al inventario una sola vez.
     * No se permite eliminar ítems de una orden {@code FINALIZADO}, {@code ENTREGADO} o
     * {@code ANULADA} (400) ni de una orden con factura emitida (409). La baja se
     * registra en la auditoría con la acción {@code DELETE}.</p>
     *
     * @param itemId identificador del ítem
     * @throws ResourceNotFoundException si el ítem no existe
     * @throws IllegalArgumentException  si la orden está cerrada
     * @throws DuplicateResourceException si la orden ya tiene una factura emitida
     */
    @Transactional
    public void eliminarItem(Long itemId) {
        ItemOrdenTrabajo item = itemOrdenTrabajoRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Item no encontrado"));
        validarDetalleModificable(item.getWorkOrder(), "eliminar ítems de");
        String orderNumber = item.getWorkOrder() != null ? item.getWorkOrder().getOrderNumber() : "?";

        // Devolver el stock del repuesto al inventario.
        if (item.getProduct() != null) {
            int qty = item.getQuantity() != null ? item.getQuantity() : 0;
            if (qty > 0) {
                productoService.aplicarCambioStock(item.getProduct().getId(),
                        new AjusteStockRequest(qty, "IN", "OT-" + orderNumber));
            }
        }

        itemOrdenTrabajoRepository.delete(item);
        auditoriaService.registrar("DELETE", "ITEM_ORDEN", itemId,
                "Item eliminado de la orden " + orderNumber + ": " + item.getDescription());
    }

    /**
     * Valida que el detalle de la orden pueda modificarse.
     *
     * <p>Se bloquea con 400 si la orden está {@code FINALIZADO}, {@code ENTREGADO} o
     * {@code ANULADA}, y con 409 si ya existe una factura emitida. Así no se altera el
     * detalle de una orden cerrada ni se devuelve stock dos veces.</p>
     *
     * @param orden  orden a la que pertenece el detalle; puede ser {@code null}
     * @param accion acción funcional usada en el mensaje de error
     * @throws IllegalArgumentException   si la orden está cerrada
     * @throws DuplicateResourceException si la orden ya fue facturada
     */
    private void validarDetalleModificable(OrdenTrabajo orden, String accion) {
        if (orden == null) {
            return;
        }
        String estado = normalizarEstado(orden.getStatus(), "");
        if (ESTADOS_DETALLE_BLOQUEADOS.contains(estado)) {
            throw new IllegalArgumentException("No se puede " + accion + " la orden " + orden.getOrderNumber()
                    + " porque está en estado '" + estado + "'");
        }
        if (orden.getId() != null && facturaRepository.findByWorkOrderId(orden.getId()).isPresent()) {
            throw new DuplicateResourceException("La orden " + orden.getOrderNumber()
                    + " ya tiene una factura emitida; su detalle no puede modificarse");
        }
    }

    /**
     * Cambia el estado de un ítem de una orden de trabajo.
     *
     * <p>El estado se normaliza a mayúsculas y respeta la máquina de ítems:
     * {@code PENDING → IN_PROGRESS}, {@code IN_PROGRESS → PENDING} (pausa/reversión) e
     * {@code IN_PROGRESS → COMPLETED}. {@code COMPLETED} es terminal y cualquier valor
     * desconocido o transición no permitida se rechaza con {@link IllegalArgumentException}.
     * Al pasar a {@code IN_PROGRESS} se fija la fecha de inicio si aún no la tenía, y al
     * pasar a {@code COMPLETED} se fija la fecha de fin. El cambio se registra en la
     * auditoría.</p>
     *
     * @param itemId identificador del ítem
     * @param status nuevo estado del ítem
     * @return el ítem actualizado en formato {@code Map}
     * @throws ResourceNotFoundException si el ítem no existe
     * @throws IllegalArgumentException  si el estado es desconocido o la transición no está permitida
     */
    @Transactional
    public Map<String, Object> actualizarEstadoItem(Long itemId, String status) {
        String nuevo = normalizarEstado(status, "El estado del ítem es obligatorio");
        if (!TRANSICIONES_ITEM.containsKey(nuevo)) {
            throw new IllegalArgumentException("Estado de ítem no reconocido: '" + status
                    + "'. Estados válidos: PENDING, IN_PROGRESS, COMPLETED");
        }

        ItemOrdenTrabajo item = itemOrdenTrabajoRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Item no encontrado"));
        String anterior = normalizarEstado(item.getStatus(), "");

        if (nuevo.equals(anterior)) {
            return aRespuestaItem(item);
        }

        java.util.Set<String> permitidos = TRANSICIONES_ITEM.getOrDefault(anterior, java.util.Set.of());
        if (!permitidos.contains(nuevo)) {
            throw new IllegalArgumentException("No se puede pasar el ítem '" + item.getDescription()
                    + "' de '" + anterior + "' a '" + nuevo + "'. Transiciones permitidas desde '"
                    + anterior + "': "
                    + (permitidos.isEmpty() ? "ninguna (estado terminal)" : String.join(", ", permitidos)));
        }

        item.setStatus(nuevo);

        if ("IN_PROGRESS".equals(nuevo) && item.getStartDate() == null) {
            item.setStartDate(LocalDateTime.now());
        } else if ("COMPLETED".equals(nuevo)) {
            item.setEndDate(LocalDateTime.now());
        }

        ItemOrdenTrabajo guardada = itemOrdenTrabajoRepository.save(item);
        auditoriaService.registrar("STATUS", "ITEM_ORDEN", guardada.getId(),
                "Item '" + guardada.getDescription() + "' de la orden "
                        + (guardada.getWorkOrder() != null ? guardada.getWorkOrder().getOrderNumber() : "?")
                        + " cambió de " + anterior + " a " + nuevo);
        return aRespuestaItem(guardada);
    }

    /**
     * Lista los ítems de trabajo asignados a un mecánico.
     *
     * @param mechanicId identificador del mecánico
     * @return los ítems asignados en formato {@code Map}
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> obtenerMisTrabajos(Long mechanicId) {
        return itemOrdenTrabajoRepository.findByMechanicId(mechanicId).stream()
                .map(this::aRespuestaItem).toList();
    }

    private OrdenTrabajo obtenerEntidadPorId(Long id) {
        return ordenTrabajoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orden de trabajo no encontrada"));
    }

    /**
     * Resuelve el usuario autenticado desde el contexto de seguridad.
     *
     * @return el usuario actual o {@code null} si no hay una sesión autenticada
     */
    private Usuario usuarioActual() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UserDetailsImpl principal) {
            return usuarioRepository.findById(principal.getId()).orElse(null);
        }
        return null;
    }

    private Map<String, Object> aRespuesta(OrdenTrabajo o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNumber", o.getOrderNumber());
        m.put("receptionDate", o.getReceptionDate() != null ? o.getReceptionDate().toString() : null);
        m.put("currentMileage", o.getCurrentMileage());
        m.put("fuelLevel", o.getFuelLevel());
        m.put("customerSymptoms", o.getCustomerSymptoms());
        m.put("technicalDiagnosis", o.getTechnicalDiagnosis());
        m.put("priority", o.getPriority());
        m.put("status", o.getStatus());
        m.put("visualDamages", o.getVisualDamages());

        if (o.getCustomer() != null) {
            Cliente c = o.getCustomer();
            Map<String, Object> cust = new LinkedHashMap<>();
            cust.put("id", c.getId());
            cust.put("code", c.getCode());
            cust.put("firstName", c.getFirstName());
            cust.put("lastName", c.getLastName());
            cust.put("documentNumber", c.getDocumentNumber());
            cust.put("phone", c.getPhone());
            m.put("customer", cust);
        }

        if (o.getVehicle() != null) {
            Vehiculo v = o.getVehicle();
            Map<String, Object> veh = new LinkedHashMap<>();
            veh.put("id", v.getId());
            veh.put("code", v.getCode());
            veh.put("plate", v.getPlate());
            veh.put("brand", v.getBrand());
            veh.put("model", v.getModel());
            veh.put("year", v.getYear());
            veh.put("color", v.getColor());
            m.put("vehicle", veh);
        }

        if (o.getAppointment() != null) {
            m.put("appointmentId", o.getAppointment().getId());
        }

        if (o.getMechanic() != null) {
            Usuario mecanico = o.getMechanic();
            Map<String, Object> mech = new LinkedHashMap<>();
            mech.put("id", mecanico.getId());
            mech.put("name", mecanico.getName());
            mech.put("lastName", mecanico.getLastName());
            mech.put("fullName", (mecanico.getName() + " "
                    + (mecanico.getLastName() == null ? "" : mecanico.getLastName())).trim());
            m.put("mechanic", mech);
        }

        List<ItemOrdenTrabajo> itemsOrden = o.getItems() != null ? o.getItems() : List.of();
        List<Map<String, Object>> items = itemsOrden.stream().map(this::aRespuestaItem).toList();
        m.put("items", items);

        BigDecimal total = itemsOrden.stream()
                .map(i -> i.getPrice() != null
                        ? i.getPrice().multiply(BigDecimal.valueOf(i.getQuantity() != null ? i.getQuantity() : 1))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        m.put("totalAmount", total);

        return m;
    }

    private Map<String, Object> aRespuestaItem(ItemOrdenTrabajo it) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", it.getId());
        m.put("description", it.getDescription());
        m.put("price", it.getPrice());
        m.put("quantity", it.getQuantity());
        m.put("status", it.getStatus());
        m.put("startDate", it.getStartDate() != null ? it.getStartDate().toString() : null);
        m.put("endDate", it.getEndDate() != null ? it.getEndDate().toString() : null);
        m.put("observations", it.getObservations());

        if (it.getServiceCatalog() != null) {
            ServicioCatalogo sc = it.getServiceCatalog();
            Map<String, Object> svc = new LinkedHashMap<>();
            svc.put("id", sc.getId());
            svc.put("code", sc.getCode());
            svc.put("name", sc.getName());
            m.put("serviceCatalog", svc);
        }

        if (it.getProduct() != null) {
            Producto pr = it.getProduct();
            Map<String, Object> prod = new LinkedHashMap<>();
            prod.put("id", pr.getId());
            prod.put("code", pr.getCode());
            prod.put("name", pr.getName());
            m.put("product", prod);
        }

        if (it.getMechanic() != null) {
            Usuario u = it.getMechanic();
            Map<String, Object> mech = new LinkedHashMap<>();
            mech.put("id", u.getId());
            mech.put("name", u.getName());
            mech.put("lastName", u.getLastName());
            m.put("mechanic", mech);
        }

        if (it.getWorkOrder() != null) {
            Map<String, Object> wo = new LinkedHashMap<>();
            wo.put("id", it.getWorkOrder().getId());
            wo.put("orderNumber", it.getWorkOrder().getOrderNumber());
            wo.put("priority", it.getWorkOrder().getPriority());
            wo.put("status", it.getWorkOrder().getStatus());
            wo.put("appointmentId", it.getWorkOrder().getAppointment() != null
                    ? it.getWorkOrder().getAppointment().getId()
                    : null);
            if (it.getWorkOrder().getVehicle() != null) {
                Map<String, Object> veh = new LinkedHashMap<>();
                veh.put("plate", it.getWorkOrder().getVehicle().getPlate());
                veh.put("brand", it.getWorkOrder().getVehicle().getBrand());
                veh.put("model", it.getWorkOrder().getVehicle().getModel());
                wo.put("vehicle", veh);
            }
            if (it.getWorkOrder().getCustomer() != null) {
                Map<String, Object> cust = new LinkedHashMap<>();
                cust.put("firstName", it.getWorkOrder().getCustomer().getFirstName());
                cust.put("lastName", it.getWorkOrder().getCustomer().getLastName());
                wo.put("customer", cust);
            }
            m.put("workOrder", wo);
        }

        return m;
    }
}