package com.sigtm.backend.service;

import com.sigtm.backend.dto.CitaRequest;
import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.Cita;
import com.sigtm.backend.model.Cliente;
import com.sigtm.backend.model.Usuario;
import com.sigtm.backend.model.Vehiculo;
import com.sigtm.backend.repository.CitaRepository;
import com.sigtm.backend.repository.ClienteRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.repository.VehiculoRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Administra las citas de los clientes para sus vehículos, desde el registro inicial
 * hasta los cambios de estado.
 *
 * <p>Las citas nacen siempre en estado {@code PENDING} y toda creación o cambio de
 * estado queda registrado en la auditoría.</p>
 */
@Service
@RequiredArgsConstructor
public class CitaService {

    /** Estados que puede adoptar una cita. */
    private static final Set<String> ESTADOS_VALIDOS = Set.of(
            "PENDING", "CONFIRMED", "IN_PROCESS", "COMPLETED", "CANCELLED", "NO_SHOW");

    /** Prioridades admitidas por la agenda. */
    private static final Set<String> PRIORIDADES_VALIDAS = Set.of("NORMAL", "ALTA", "URGENTE");

    /** Estados que ocupan un horario en la agenda y, por tanto, bloquean solapamientos. */
    private static final List<String> ESTADOS_ACTIVOS = List.of("PENDING", "CONFIRMED", "IN_PROCESS");

    /** Duración usada para calcular el intervalo cuando la cita no la especifica. */
    private static final int DURACION_PREDETERMINADA_MINUTOS = 60;

    /** Identificador usado en la edición para dejar la cita sin mecánico. */
    private static final long MECANICO_SIN_ASIGNAR = 0L;

    /** Nombre del rol que identifica a un mecánico. */
    private static final String ROL_MECANICO = "ROLE_MECHANIC";

    /** Mensaje funcional cuando el usuario indicado no puede atender citas. */
    private static final String MENSAJE_MECANICO_NO_VALIDO =
            "El usuario seleccionado no es un mecánico activo";

    private final CitaRepository citaRepository;
    private final ClienteRepository clienteRepository;
    private final VehiculoRepository vehiculoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final NotificacionService notificacionService;

    /**
     * Lista todas las citas registradas en el sistema.
     *
     * <p>Cada cita se devuelve en formato {@code Map} con los datos del cliente y del
     * vehículo resumidos.</p>
     *
     * @return la lista completa de citas
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> obtenerTodas() {
        return citaRepository.findAll().stream().map(this::aMapa).toList();
    }

    /**
     * Busca citas con pestaña, búsqueda, filtro de estado, paginación y resumen.
     *
     * @param page   página solicitada, empezando en cero
     * @param size   tamaño de página; se limita a 100
     * @param tab    {@code proximas} o {@code historial}
     * @param search texto libre opcional
     * @param status estado exacto o {@code TODAS}
     * @return página de citas y resumen de la agenda
     */
    @Transactional(readOnly = true)
    public Map<String, Object> buscarPaginado(
            int page,
            int size,
            String tab,
            String search,
            String status
    ) {
        int pageIndex = Math.max(0, page);
        int pageSize = Math.min(100, Math.max(1, size));
        String pestaña = "historial".equalsIgnoreCase(tab) ? "historial" : "proximas";
        String texto = search == null ? null : search.trim().toLowerCase(Locale.ROOT);
        String estado = status == null ? "TODAS" : status.trim().toUpperCase(Locale.ROOT);
        List<String> activas = ESTADOS_ACTIVOS;

        Specification<Cita> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add("historial".equals(pestaña)
                    ? cb.not(root.get("status").in(activas))
                    : root.get("status").in(activas));

            if (!"TODAS".equals(estado)) {
                predicates.add(cb.equal(root.get("status"), estado));
            }
            if (texto != null && !texto.isBlank()) {
                Join<Cita, Cliente> cliente = root.join("customer", JoinType.LEFT);
                Join<Cita, Vehiculo> vehiculo = root.join("vehicle", JoinType.LEFT);
                String like = "%" + texto + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("requestedService")), like),
                        cb.like(cb.lower(cliente.get("firstName")), like),
                        cb.like(cb.lower(cliente.get("lastName")), like),
                        cb.like(cb.lower(cliente.get("documentNumber")), like),
                        cb.like(cb.lower(vehiculo.get("plate")), like),
                        cb.like(cb.lower(vehiculo.get("brand")), like),
                        cb.like(cb.lower(vehiculo.get("model")), like)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Sort orden = "historial".equals(pestaña)
                ? Sort.by(Sort.Direction.DESC, "appointmentDate")
                    .and(Sort.by(Sort.Direction.DESC, "appointmentTime"))
                : Sort.by(Sort.Direction.ASC, "appointmentDate")
                    .and(Sort.by(Sort.Direction.ASC, "appointmentTime"));

        Page<Cita> resultado = citaRepository.findAll(spec, PageRequest.of(pageIndex, pageSize, orden));

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("content", resultado.getContent().stream().map(this::aMapa).toList());
        respuesta.put("page", resultado.getNumber() + 1);
        respuesta.put("size", resultado.getSize());
        respuesta.put("totalElements", resultado.getTotalElements());
        respuesta.put("totalPages", resultado.getTotalPages());
        respuesta.put("summary", resumenCitas(activas));
        return respuesta;
    }

    private Map<String, Object> resumenCitas(List<String> activas) {
        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("upcoming", citaRepository.countByStatusIn(activas));
        resumen.put("confirmed", citaRepository.countByStatus("CONFIRMED"));
        resumen.put("inProcess", citaRepository.countByStatus("IN_PROCESS"));
        resumen.put("completed", citaRepository.countByStatus("COMPLETED"));
        resumen.put("history", citaRepository.countByStatusNotIn(activas));
        return resumen;
    }

    /**
     * Obtiene una cita por su identificador.
     *
     * <p>Si la cita no existe se lanza {@code RuntimeException} con el mensaje
     * «Cita no encontrada».</p>
     *
     * @param id identificador de la cita
     * @return la cita solicitada en formato {@code Map}
     */
    @Transactional(readOnly = true)
    public Map<String, Object> obtenerPorId(Long id) {
        return aMapa(citaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada")));
    }

    /**
     * Lista las citas programadas para una fecha concreta.
     *
     * <p>Cada cita se devuelve en formato {@code Map} con los datos del cliente y del
     * vehículo resumidos.</p>
     *
     * @param date fecha de la cita
     * @return las citas de esa fecha
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> obtenerPorFecha(LocalDate date) {
        return citaRepository.findByAppointmentDate(date).stream().map(this::aMapa).toList();
    }

    /**
     * Registra una nueva cita para un cliente y su vehículo.
     *
     * <p>La cita nace siempre en estado {@code PENDING}. Si el cliente o el vehículo no
     * existen se lanza {@code RuntimeException}. No se permiten fechas ni horas pasadas
     * ni el solapamiento con otra cita activa del mismo vehículo; ambos casos producen
     * {@code IllegalArgumentException}.</p>
     *
     * <p>El mecánico es opcional: si {@code mechanicId} llega informado debe existir
     * (404 si no se encuentra) y ser un usuario activo con rol {@code ROLE_MECHANIC}
     * (400 en caso contrario). Además, su agenda tampoco puede solaparse con el nuevo
     * horario. La creación queda registrada en la auditoría con la acción
     * {@code CREATE}.</p>
     *
     * @param customerId identificador del cliente
     * @param vehicleId  identificador del vehículo
     * @param cita       datos de la cita a registrar
     * @return la cita creada en formato {@code Map}
     */
    @Transactional
    public Map<String, Object> crearCita(Long customerId, Long vehicleId, CitaRequest solicitud) {
        Cliente customer = clienteRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));
        Vehiculo vehicle = vehiculoRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado"));

        if (vehicle.getCustomer() == null || !vehicle.getCustomer().getId().equals(customerId)) {
            throw new IllegalArgumentException(
                    "El vehículo seleccionado no pertenece al cliente indicado");
        }

        Usuario mechanic = resolverMecanico(solicitud.mechanicId(), null);

        validarProgramacion(
                solicitud.appointmentDate(),
                solicitud.appointmentTime(),
                duracionEfectiva(solicitud.estimatedDurationMinutes()),
                vehicleId,
                mechanic,
                null);

        Cita cita = Cita.builder()
                .customer(customer)
                .vehicle(vehicle)
                .appointmentDate(solicitud.appointmentDate())
                .appointmentTime(solicitud.appointmentTime())
                .requestedService(solicitud.requestedService().trim())
                .priority(normalizarPrioridad(solicitud.priority()))
                .estimatedDurationMinutes(solicitud.estimatedDurationMinutes())
                .observations(limpiar(solicitud.observations()))
                .mechanic(mechanic)
                .status("PENDING")
                .build();

        Cita guardada = citaRepository.save(cita);
        auditoriaService.registrar("CREATE", "CITA", guardada.getId(),
                "Registro de cita para el vehículo placa " + vehicle.getPlate()
                        + " el " + guardada.getAppointmentDate().format(DateTimeFormatter.ISO_LOCAL_DATE));
        return aMapa(guardada);
    }

    /**
     * Cambia el estado de una cita.
     *
     * <p>Si la cita no existe se lanza {@code RuntimeException}. El cambio se registra
     * en la auditoría con la acción {@code STATUS} indicando el estado anterior y el
     * nuevo.</p>
     *
     * @param id     identificador de la cita
     * @param status nuevo estado de la cita
     * @return la cita actualizada en formato {@code Map}
     */
    @Transactional
    public Map<String, Object> actualizarEstado(Long id, String status) {
        Cita cita = citaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));
        if (status == null || !ESTADOS_VALIDOS.contains(status.trim().toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Estado de cita no válido");
        }
        String nuevoEstado = status.trim().toUpperCase(Locale.ROOT);
        String anterior = cita.getStatus();
        cita.setStatus(nuevoEstado);
        Cita guardada = citaRepository.save(cita);
        if ("CONFIRMED".equals(nuevoEstado)) {
            String cliente = guardada.getCustomer() == null
                    ? "cliente"
                    : guardada.getCustomer().getFirstName() + " " + guardada.getCustomer().getLastName();
            notificacionService.notificarRol(
                    List.of("ROLE_RECEPTIONIST", "ROLE_ADMIN", "ROLE_MANAGER"),
                    "CITAS",
                    "Cita confirmada",
                    "La cita de " + cliente + " para el vehículo "
                            + (guardada.getVehicle() == null ? "—" : guardada.getVehicle().getPlate())
                            + " quedó confirmada.",
                    "/citas");
        }
        auditoriaService.registrar("STATUS", "CITA", guardada.getId(),
                "Cita pasó de " + anterior + " a " + nuevoEstado + " (vehículo " + guardada.getVehicle().getPlate() + ")");
        return aMapa(guardada);
    }

    /**
     * Actualiza la fecha, hora, servicio, observaciones y mecánico de una cita pendiente.
     *
     * <p>Por seguridad solo se permiten cambios mientras la cita está en estado
     * {@code PENDING}; una cita confirmada, en proceso o cerrada debe gestionarse
     * desde su flujo de estado. Tampoco se admiten fechas u horas pasadas ni
     * solapamientos con otras citas activas del vehículo o de su mecánico, excluyendo
     * la propia cita.</p>
     *
     * <p>Respecto al mecánico: {@code mechanicId} {@code null} conserva el asignado
     * actualmente y {@code 0} lo quita; cualquier otro valor debe corresponder a un
     * usuario activo con rol {@code ROLE_MECHANIC} (404 si no existe, 400 si no es
     * válido). El cambio queda auditado.</p>
     *
     * @param id    identificador de la cita
     * @param datos nuevos datos de la cita
     * @return la cita actualizada en formato {@code Map}
     */
    @Transactional
    public Map<String, Object> actualizarCita(Long id, CitaRequest datos) {
        Cita cita = citaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));
        if (!java.util.Set.of("PENDING", "IN_PROCESS").contains(cita.getStatus())) {
            throw new IllegalArgumentException("Solo se pueden editar citas pendientes o en proceso");
        }
        if (datos.appointmentDate() == null || datos.appointmentTime() == null
                || datos.requestedService() == null || datos.requestedService().isBlank()) {
            throw new IllegalArgumentException("La fecha, la hora y el servicio son obligatorios");
        }

        Usuario mechanic = resolverMecanico(datos.mechanicId(), cita.getMechanic());

        int duracion = datos.estimatedDurationMinutes() != null
                ? duracionEfectiva(datos.estimatedDurationMinutes())
                : duracionEfectiva(cita.getEstimatedDurationMinutes());
        validarProgramacion(
                datos.appointmentDate(),
                datos.appointmentTime(),
                duracion,
                cita.getVehicle() == null ? null : cita.getVehicle().getId(),
                mechanic,
                cita.getId());

        cita.setAppointmentDate(datos.appointmentDate());
        cita.setAppointmentTime(datos.appointmentTime());
        cita.setRequestedService(datos.requestedService().trim());
        cita.setObservations(limpiar(datos.observations()));
        cita.setMechanic(mechanic);
        if (datos.priority() != null && !datos.priority().isBlank()) {
            cita.setPriority(normalizarPrioridad(datos.priority()));
        }
        if (datos.estimatedDurationMinutes() != null) {
            cita.setEstimatedDurationMinutes(datos.estimatedDurationMinutes());
        }

        Cita guardada = citaRepository.save(cita);
        auditoriaService.registrar("UPDATE", "CITA", guardada.getId(),
                "Actualización de cita para el vehículo "
                        + (guardada.getVehicle() == null ? "sin vehículo" : guardada.getVehicle().getPlate()));
        return aMapa(guardada);
    }

    /**
     * Elimina una cita pendiente.
     *
     * <p>No se permite eliminar citas confirmadas, en proceso o cerradas. Si la
     * cita ya originó una orden de trabajo, la restricción de integridad impide
     * borrarla y se devuelve un mensaje funcional.</p>
     *
     * @param id identificador de la cita
     */
    @Transactional
    public void eliminarCita(Long id) {
        Cita cita = citaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));
        if (!java.util.Set.of("PENDING", "IN_PROCESS").contains(cita.getStatus())) {
            throw new IllegalArgumentException("Solo se pueden eliminar citas pendientes o en proceso");
        }
        try {
            citaRepository.delete(cita);
            citaRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException(
                    "No se puede eliminar una cita que ya tiene una orden de trabajo asociada");
        }
        auditoriaService.registrar("DELETE", "CITA", id, "Cita pendiente eliminada");
    }

    /**
     * Resuelve el mecánico que debe quedar asignado a la cita.
     *
     * <p>Con {@code mechanicId} {@code null} se conserva el mecánico recibido en
     * {@code actual} (útil al editar), mientras que {@value #MECANICO_SIN_ASIGNAR}
     * lo quita. Cualquier otro valor debe identificar a un usuario existente y
     * activo con rol {@code ROLE_MECHANIC}.</p>
     *
     * @param mechanicId identificador solicitado; puede ser {@code null}
     * @param actual     mecánico actualmente asignado; puede ser {@code null}
     * @return el mecánico resultante o {@code null} si la cita queda sin asignar
     * @throws ResourceNotFoundException si el usuario indicado no existe
     * @throws IllegalArgumentException  si el usuario no es un mecánico activo
     */
    private Usuario resolverMecanico(Long mechanicId, Usuario actual) {
        if (mechanicId == null) {
            return actual;
        }
        if (mechanicId == MECANICO_SIN_ASIGNAR) {
            return null;
        }
        if (mechanicId < 0) {
            throw new IllegalArgumentException("El mecánico indicado no es válido");
        }

        Usuario usuario = usuarioRepository.findById(mechanicId)
                .orElseThrow(() -> new ResourceNotFoundException("Mecánico no encontrado"));

        boolean activo = Boolean.TRUE.equals(usuario.getActive());
        boolean esMecanico = usuario.getRole() != null
                && ROL_MECANICO.equals(usuario.getRole().getName());
        if (!activo || !esMecanico) {
            throw new IllegalArgumentException(MENSAJE_MECANICO_NO_VALIDO);
        }
        return usuario;
    }

    /**
     * Valida que la cita se programe en un horario futuro y sin solapamientos.
     *
     * <p>El intervalo ocupado es {@code [hora, hora + duración)}. Solo se consideran
     * las citas activas del mismo vehículo y, cuando la cita tiene mecánico asignado,
     * las del mismo mecánico. Al editar se excluye la propia cita mediante
     * {@code citaExcluida}.</p>
     *
     * @param fecha        fecha de la cita
     * @param hora         hora de inicio de la cita
     * @param duracion     duración en minutos del intervalo
     * @param vehicleId    vehículo de la cita; puede ser {@code null}
     * @param mechanic     mecánico asignado; puede ser {@code null}
     * @param citaExcluida identificador de la cita que se está editando; {@code null} al crear
     */
    private void validarProgramacion(
            LocalDate fecha,
            LocalTime hora,
            int duracion,
            Long vehicleId,
            Usuario mechanic,
            Long citaExcluida) {
        validarFechaYHoraFuturas(fecha, hora);
        if (vehicleId != null) {
            List<Cita> delVehiculo = citaRepository
                    .findByVehicleIdAndAppointmentDateAndStatusIn(vehicleId, fecha, ESTADOS_ACTIVOS);
            if (haySolapamiento(delVehiculo, hora, duracion, citaExcluida)) {
                throw new IllegalArgumentException("El vehículo ya tiene una cita en ese horario");
            }
        }
        if (mechanic != null && mechanic.getId() != null) {
            List<Cita> delMecanico = citaRepository
                    .findByMechanicIdAndAppointmentDateAndStatusIn(
                            mechanic.getId(), fecha, ESTADOS_ACTIVOS);
            if (haySolapamiento(delMecanico, hora, duracion, citaExcluida)) {
                throw new IllegalArgumentException("El mecánico ya tiene una cita en ese horario");
            }
        }
    }

    /**
     * Rechaza las citas programadas en una fecha anterior a hoy o, siendo hoy, en una
     * hora ya transcurrida.
     *
     * @param fecha fecha de la cita
     * @param hora  hora de la cita
     */
    private void validarFechaYHoraFuturas(LocalDate fecha, LocalTime hora) {
        LocalDate hoy = LocalDate.now();
        if (fecha.isBefore(hoy)) {
            throw new IllegalArgumentException("No se puede programar una cita en una fecha pasada");
        }
        if (fecha.isEqual(hoy) && hora.isBefore(LocalTime.now())) {
            throw new IllegalArgumentException("No se puede programar una cita en una hora pasada");
        }
    }

    /**
     * Indica si el intervalo solicitado se solapa con alguna de las citas indicadas.
     *
     * @param citas        citas activas candidatas
     * @param hora         hora de inicio solicitada
     * @param duracion     duración solicitada en minutos
     * @param citaExcluida cita que debe ignorarse por ser la que se edita
     * @return {@code true} si existe solapamiento
     */
    private boolean haySolapamiento(
            List<Cita> citas, LocalTime hora, int duracion, Long citaExcluida) {
        if (citas == null || citas.isEmpty()) {
            return false;
        }
        for (Cita otra : citas) {
            if (otra == null || otra.getAppointmentTime() == null) {
                continue;
            }
            if (citaExcluida != null && citaExcluida.equals(otra.getId())) {
                continue;
            }
            int otraDuracion = duracionEfectiva(otra.getEstimatedDurationMinutes());
            if (seSolapan(hora, duracion, otra.getAppointmentTime(), otraDuracion)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Compara dos intervalos semiabiertos {@code [inicio, inicio + duración)}.
     *
     * @param inicioA   inicio del primer intervalo
     * @param duracionA duración del primer intervalo en minutos
     * @param inicioB   inicio del segundo intervalo
     * @param duracionB duración del segundo intervalo en minutos
     * @return {@code true} si ambos intervalos comparten algún instante
     */
    private boolean seSolapan(LocalTime inicioA, int duracionA, LocalTime inicioB, int duracionB) {
        LocalTime finA = finDelIntervalo(inicioA, duracionA);
        LocalTime finB = finDelIntervalo(inicioB, duracionB);
        return inicioA.isBefore(finB) && inicioB.isBefore(finA);
    }

    /**
     * Calcula el final del intervalo. Si la duración cruza la medianoche, el
     * intervalo se acota al final del día para no invadir la jornada siguiente.
     *
     * @param inicio   hora de inicio
     * @param duracion duración en minutos, siempre positiva
     * @return la hora de finalización
     */
    private LocalTime finDelIntervalo(LocalTime inicio, int duracion) {
        LocalTime fin = inicio.plusMinutes(Math.max(1, duracion));
        return fin.isAfter(inicio) ? fin : LocalTime.MAX;
    }

    /**
     * Normaliza la duración estimada: usa {@value #DURACION_PREDETERMINADA_MINUTOS}
     * minutos cuando el valor es nulo o no positivo.
     *
     * @param duracion duración informada por el cliente
     * @return la duración efectiva en minutos
     */
    private int duracionEfectiva(Integer duracion) {
        return duracion == null || duracion <= 0
                ? DURACION_PREDETERMINADA_MINUTOS
                : duracion;
    }

    private String normalizarPrioridad(String priority) {
        if (priority == null || priority.isBlank()) {
            return "NORMAL";
        }
        String valor = priority.trim().toUpperCase(Locale.ROOT);
        if (!PRIORIDADES_VALIDAS.contains(valor)) {
            throw new IllegalArgumentException("La prioridad debe ser NORMAL, ALTA o URGENTE");
        }
        return valor;
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private Map<String, Object> aMapa(Cita a) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", a.getId());
        m.put("appointmentDate", a.getAppointmentDate() == null ? null
                : a.getAppointmentDate().format(DateTimeFormatter.ISO_LOCAL_DATE));
        m.put("appointmentTime", a.getAppointmentTime() == null ? null
                : a.getAppointmentTime().format(DateTimeFormatter.ISO_LOCAL_TIME).substring(0, 5));
        m.put("requestedService", a.getRequestedService());
        m.put("priority", a.getPriority());
        m.put("status", a.getStatus());
        m.put("observations", a.getObservations());

        if (a.getCustomer() != null) {
            Map<String, Object> c = new HashMap<>();
            c.put("id", a.getCustomer().getId());
            c.put("code", a.getCustomer().getCode());
            c.put("firstName", a.getCustomer().getFirstName());
            c.put("lastName", a.getCustomer().getLastName());
            c.put("documentNumber", a.getCustomer().getDocumentNumber());
            m.put("customer", c);
        }
        if (a.getVehicle() != null) {
            Map<String, Object> v = new HashMap<>();
            v.put("id", a.getVehicle().getId());
            v.put("plate", a.getVehicle().getPlate());
            v.put("brand", a.getVehicle().getBrand());
            v.put("model", a.getVehicle().getModel());
            m.put("vehicle", v);
        }
        if (a.getMechanic() != null) {
            Map<String, Object> mecanico = new HashMap<>();
            mecanico.put("id", a.getMechanic().getId());
            mecanico.put("name", a.getMechanic().getName());
            mecanico.put("lastName", a.getMechanic().getLastName());
            mecanico.put("fullName", nombreCompleto(a.getMechanic()));
            m.put("mechanic", mecanico);
        }
        return m;
    }

    /**
     * Compone el nombre completo de un mecánico para mostrarlo en la agenda.
     *
     * @param usuario mecánico asignado
     * @return nombre y apellidos unidos por un espacio, sin espacios sobrantes
     */
    private String nombreCompleto(Usuario usuario) {
        String nombre = usuario.getName() == null ? "" : usuario.getName().trim();
        String apellidos = usuario.getLastName() == null ? "" : usuario.getLastName().trim();
        return (nombre + " " + apellidos).trim();
    }
}
