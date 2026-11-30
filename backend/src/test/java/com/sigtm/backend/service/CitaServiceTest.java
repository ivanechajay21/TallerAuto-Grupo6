package com.sigtm.backend.service;

import com.sigtm.backend.dto.CitaRequest;
import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.Cita;
import com.sigtm.backend.model.Cliente;
import com.sigtm.backend.model.Rol;
import com.sigtm.backend.model.Usuario;
import com.sigtm.backend.model.Vehiculo;
import com.sigtm.backend.repository.CitaRepository;
import com.sigtm.backend.repository.ClienteRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.repository.VehiculoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Pruebas de caracterización de agenda, relaciones y estados de las citas. */
@ExtendWith(MockitoExtension.class)
class CitaServiceTest {

    /** Fecha futura estable para las citas válidas de las pruebas. */
    private static final LocalDate MANANA = LocalDate.now().plusDays(1);

    @Mock private CitaRepository citas;
    @Mock private ClienteRepository clientes;
    @Mock private VehiculoRepository vehiculos;
    @Mock private UsuarioRepository usuarios;
    @Mock private AuditoriaService auditoria;
    @Mock private NotificacionService notificaciones;

    private CitaService service() {
        return new CitaService(citas, clientes, vehiculos, usuarios, auditoria, notificaciones);
    }

    @Test
    void creaCitaPendienteYExponeResumenDeClienteYVehiculo() {
        Cliente cliente = Cliente.builder().id(3L).code("CLI-3").firstName("Ana").lastName("López").documentNumber("74125896").build();
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic").customer(cliente).build();
        when(clientes.findById(3L)).thenReturn(Optional.of(cliente));
        when(vehiculos.findById(7L)).thenReturn(Optional.of(vehicle));
        when(citas.save(any())).thenAnswer(i -> { Cita saved = i.getArgument(0); saved.setId(18L); return saved; });

        Map<String, Object> result = service().crearCita(3L, 7L, solicitud("Mantenimiento"));

        ArgumentCaptor<Cita> captor = ArgumentCaptor.forClass(Cita.class);
        verify(citas).save(captor.capture());
        Cita guardada = captor.getValue();
        assertEquals("PENDING", guardada.getStatus());
        assertEquals(cliente, guardada.getCustomer());
        assertEquals(vehicle, guardada.getVehicle());
        assertEquals(MANANA.toString(), result.get("appointmentDate"));
        assertEquals("09:30", result.get("appointmentTime"));
        assertEquals("Ana", ((Map<?, ?>) result.get("customer")).get("firstName"));
        assertEquals("ABC-123", ((Map<?, ?>) result.get("vehicle")).get("plate"));
        verify(auditoria).registrar(eq("CREATE"), eq("CITA"), eq(18L), contains("ABC-123"));
    }

    @Test
    void noCreaCitaSiElClienteNoExiste() {
        when(clientes.findById(99L)).thenReturn(Optional.empty());

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> service().crearCita(99L, 7L, solicitud("Mantenimiento")));

        assertEquals("Cliente no encontrado", error.getMessage());
        verifyNoInteractions(vehiculos, citas, auditoria);
    }

    @Test
    void noCreaCitaSiElVehiculoNoExiste() {
        when(clientes.findById(3L)).thenReturn(Optional.of(Cliente.builder().id(3L).build()));
        when(vehiculos.findById(99L)).thenReturn(Optional.empty());

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> service().crearCita(3L, 99L, solicitud("Mantenimiento")));

        assertEquals("Vehículo no encontrado", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void noCreaCitaConUnVehiculoDeOtroCliente() {
        Cliente cliente = Cliente.builder().id(3L).build();
        Vehiculo ajeno = Vehiculo.builder().id(7L).plate("OTRO-1")
                .customer(Cliente.builder().id(4L).build()).build();
        when(clientes.findById(3L)).thenReturn(Optional.of(cliente));
        when(vehiculos.findById(7L)).thenReturn(Optional.of(ajeno));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().crearCita(3L, 7L, solicitud("Mantenimiento")));

        assertTrue(error.getMessage().contains("no pertenece"));
        verify(citas, never()).save(any());
    }

    @Test
    void rechazaUnaCitaEnFechaPasada() {
        prepararClienteYVehiculo();
        CitaRequest pasada = new CitaRequest(
                LocalDate.now().minusDays(1),
                LocalTime.of(9, 30),
                "Mantenimiento",
                "NORMAL",
                60,
                null,
                null);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().crearCita(3L, 7L, pasada));

        assertEquals("No se puede programar una cita en una fecha pasada", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void rechazaUnaCitaDeHoyConHoraPasada() {
        prepararClienteYVehiculo();
        CitaRequest pasada = new CitaRequest(
                LocalDate.now(),
                LocalTime.MIDNIGHT, // cualquier hora del día ya es posterior a la medianoche
                "Mantenimiento",
                "NORMAL",
                60,
                null,
                null);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().crearCita(3L, 7L, pasada));

        assertEquals("No se puede programar una cita en una hora pasada", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void rechazaElSolapamientoDelMismoVehiculo() {
        prepararClienteYVehiculo();
        Cita existente = Cita.builder()
                .id(40L)
                .appointmentTime(LocalTime.of(10, 0))
                .estimatedDurationMinutes(null) // se asume la duración por defecto de 60 minutos
                .status("PENDING")
                .build();
        when(citas.findByVehicleIdAndAppointmentDateAndStatusIn(eq(7L), eq(MANANA), anyList()))
                .thenReturn(List.of(existente));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().crearCita(3L, 7L, solicitudEn(MANANA, 10, 30)));

        assertEquals("El vehículo ya tiene una cita en ese horario", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void permiteUnaCitaContiguaSinSolapamiento() {
        prepararClienteYVehiculo();
        Cita existente = Cita.builder()
                .id(40L)
                .appointmentTime(LocalTime.of(10, 0))
                .estimatedDurationMinutes(60)
                .status("PENDING")
                .build();
        when(citas.findByVehicleIdAndAppointmentDateAndStatusIn(eq(7L), eq(MANANA), anyList()))
                .thenReturn(List.of(existente));
        when(citas.save(any())).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> result = service().crearCita(3L, 7L, solicitudEn(MANANA, 11, 0));

        assertEquals(MANANA.toString(), result.get("appointmentDate"));
        assertEquals("11:00", result.get("appointmentTime"));
        assertEquals("Ana", ((Map<?, ?>) result.get("customer")).get("firstName"));
        verify(citas).save(any());
    }

    @Test
    void permiteSolapamientoConUnaCitaCancelada() {
        prepararClienteYVehiculo();
        when(citas.findByVehicleIdAndAppointmentDateAndStatusIn(eq(7L), eq(MANANA), anyList()))
                .thenReturn(List.of());
        when(citas.save(any())).thenAnswer(i -> i.getArgument(0));

        service().crearCita(3L, 7L, solicitudEn(MANANA, 10, 30));

        verify(citas).findByVehicleIdAndAppointmentDateAndStatusIn(
                eq(7L), eq(MANANA),
                argThat(estados -> estados.containsAll(List.of("PENDING", "CONFIRMED", "IN_PROCESS"))
                        && !estados.contains("CANCELLED")));
        verify(citas).save(any());
    }

    @Test
    void alEditarExcluyeLaPropiaCitaDelSolapamiento() {
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic").build();
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("PENDING");
        cita.setVehicle(vehicle);
        cita.setAppointmentTime(LocalTime.of(10, 0));
        when(citas.findById(18L)).thenReturn(Optional.of(cita));
        when(citas.findByVehicleIdAndAppointmentDateAndStatusIn(eq(7L), eq(MANANA), anyList()))
                .thenReturn(List.of(cita));
        when(citas.save(cita)).thenReturn(cita);

        Map<String, Object> result = service().actualizarCita(18L,
                new CitaRequest(MANANA, LocalTime.of(10, 30), "Alineación", "NORMAL", 60, null, null));

        assertEquals("10:30", result.get("appointmentTime"));
        verify(citas).save(cita);
    }

    @Test
    void rechazaElSolapamientoDelMecanicoAsignado() {
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic").build();
        Usuario mecanico = Usuario.builder().id(5L).name("Mario").lastName("Ruiz").build();
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("PENDING");
        cita.setVehicle(vehicle);
        cita.setMechanic(mecanico);
        cita.setAppointmentTime(LocalTime.of(10, 0));

        Cita otraDelMecanico = Cita.builder()
                .id(41L)
                .appointmentTime(LocalTime.of(10, 30))
                .estimatedDurationMinutes(60)
                .status("CONFIRMED")
                .build();

        when(citas.findById(18L)).thenReturn(Optional.of(cita));
        when(citas.findByVehicleIdAndAppointmentDateAndStatusIn(eq(7L), eq(MANANA), anyList()))
                .thenReturn(List.of());
        when(citas.findByMechanicIdAndAppointmentDateAndStatusIn(eq(5L), eq(MANANA), anyList()))
                .thenReturn(List.of(otraDelMecanico));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarCita(18L,
                        new CitaRequest(MANANA, LocalTime.of(11, 0), "Alineación", "NORMAL", 60, null, null)));

        assertEquals("El mecánico ya tiene una cita en ese horario", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void asignaUnMecanicoActivoAlCrearLaCita() {
        prepararClienteYVehiculo();
        Usuario mecanico = mecanico(5L, "Mario", true);
        when(usuarios.findById(5L)).thenReturn(Optional.of(mecanico));
        when(citas.save(any())).thenAnswer(i -> {
            Cita saved = i.getArgument(0);
            saved.setId(18L);
            return saved;
        });

        Map<String, Object> result = service().crearCita(3L, 7L, solicitudConMecanico(5L));

        ArgumentCaptor<Cita> captor = ArgumentCaptor.forClass(Cita.class);
        verify(citas).save(captor.capture());
        assertEquals(mecanico, captor.getValue().getMechanic());
        verify(citas).findByMechanicIdAndAppointmentDateAndStatusIn(eq(5L), eq(MANANA), anyList());
        @SuppressWarnings("unchecked")
        Map<String, Object> asignado = (Map<String, Object>) result.get("mechanic");
        assertEquals(5L, asignado.get("id"));
        assertEquals("Mario", asignado.get("name"));
        assertEquals("Mario Ruiz", asignado.get("fullName"));
    }

    @Test
    void noCreaCitaSiElMecanicoNoExiste() {
        prepararClienteYVehiculo();
        when(usuarios.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException error = assertThrows(ResourceNotFoundException.class,
                () -> service().crearCita(3L, 7L, solicitudConMecanico(99L)));

        assertEquals("Mecánico no encontrado", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void rechazaUnMecanicoInactivo() {
        prepararClienteYVehiculo();
        when(usuarios.findById(5L)).thenReturn(Optional.of(mecanico(5L, "Mario", false)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().crearCita(3L, 7L, solicitudConMecanico(5L)));

        assertEquals("El usuario seleccionado no es un mecánico activo", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void rechazaUnUsuarioQueNoTieneRolDeMecanico() {
        prepararClienteYVehiculo();
        Usuario recepcionista = Usuario.builder()
                .id(5L)
                .name("Rosa")
                .lastName("Díaz")
                .username("recepcion")
                .email("recepcion@taller.test")
                .password("secreto")
                .active(true)
                .role(Rol.builder().id(3L).name("ROLE_RECEPTIONIST").build())
                .build();
        when(usuarios.findById(5L)).thenReturn(Optional.of(recepcionista));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().crearCita(3L, 7L, solicitudConMecanico(5L)));

        assertEquals("El usuario seleccionado no es un mecánico activo", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void rechazaElSolapamientoEnLaAgendaDelMecanicoAlCrear() {
        prepararClienteYVehiculo();
        Usuario mecanico = mecanico(5L, "Mario", true);
        when(usuarios.findById(5L)).thenReturn(Optional.of(mecanico));
        Cita otraDelMecanico = Cita.builder()
                .id(41L)
                .appointmentTime(LocalTime.of(9, 0))
                .estimatedDurationMinutes(60)
                .status("CONFIRMED")
                .build();
        when(citas.findByMechanicIdAndAppointmentDateAndStatusIn(eq(5L), eq(MANANA), anyList()))
                .thenReturn(List.of(otraDelMecanico));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().crearCita(3L, 7L, solicitudConMecanico(5L)));

        assertEquals("El mecánico ya tiene una cita en ese horario", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void alEditarConservaElMecanicoSiNoSeEnvia() {
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic").build();
        Usuario mecanico = mecanico(5L, "Mario", true);
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("PENDING");
        cita.setVehicle(vehicle);
        cita.setMechanic(mecanico);
        when(citas.findById(18L)).thenReturn(Optional.of(cita));
        when(citas.save(cita)).thenReturn(cita);

        Map<String, Object> result = service().actualizarCita(18L, new CitaRequest(
                MANANA,
                LocalTime.of(10, 0),
                "Alineación",
                "NORMAL",
                60,
                null,
                null));

        assertEquals(mecanico, cita.getMechanic());
        @SuppressWarnings("unchecked")
        Map<String, Object> asignado = (Map<String, Object>) result.get("mechanic");
        assertEquals(5L, asignado.get("id"));
        verify(usuarios, never()).findById(anyLong());
        verify(citas).findByMechanicIdAndAppointmentDateAndStatusIn(eq(5L), eq(MANANA), anyList());
    }

    @Test
    void alEditarAsignaUnNuevoMecanicoYValidaSuAgenda() {
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic").build();
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("PENDING");
        cita.setVehicle(vehicle);
        cita.setMechanic(mecanico(5L, "Mario", true));
        Usuario nuevo = mecanico(6L, "Lucía", true);
        when(citas.findById(18L)).thenReturn(Optional.of(cita));
        when(usuarios.findById(6L)).thenReturn(Optional.of(nuevo));
        when(citas.save(cita)).thenReturn(cita);

        service().actualizarCita(18L, new CitaRequest(
                MANANA,
                LocalTime.of(10, 0),
                "Alineación",
                "NORMAL",
                60,
                null,
                6L));

        assertEquals(nuevo, cita.getMechanic());
        verify(citas).findByMechanicIdAndAppointmentDateAndStatusIn(eq(6L), eq(MANANA), anyList());
    }

    @Test
    void permiteQuitarElMecanicoConIdentificadorCero() {
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic").build();
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("PENDING");
        cita.setVehicle(vehicle);
        cita.setMechanic(mecanico(5L, "Mario", true));
        when(citas.findById(18L)).thenReturn(Optional.of(cita));
        when(citas.save(cita)).thenReturn(cita);

        Map<String, Object> result = service().actualizarCita(18L, new CitaRequest(
                MANANA,
                LocalTime.of(10, 0),
                "Alineación",
                "NORMAL",
                60,
                null,
                0L));

        assertNull(cita.getMechanic());
        assertFalse(result.containsKey("mechanic"));
        verify(usuarios, never()).findById(anyLong());
        verify(citas, never()).findByMechanicIdAndAppointmentDateAndStatusIn(anyLong(), any(), anyList());
    }

    @Test
    void creaUnaCitaSinMecanicoCuandoNoSeIndica() {
        prepararClienteYVehiculo();
        when(citas.save(any())).thenAnswer(i -> {
            Cita saved = i.getArgument(0);
            saved.setId(18L);
            return saved;
        });

        Map<String, Object> result = service().crearCita(3L, 7L, solicitud("Mantenimiento"));

        ArgumentCaptor<Cita> captor = ArgumentCaptor.forClass(Cita.class);
        verify(citas).save(captor.capture());
        assertNull(captor.getValue().getMechanic());
        assertFalse(result.containsKey("mechanic"));
        verify(usuarios, never()).findById(anyLong());
        verify(citas, never()).findByMechanicIdAndAppointmentDateAndStatusIn(anyLong(), any(), anyList());
    }

    @Test
    void noActualizaUnaCitaConFechaPasada() {
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("PENDING");
        when(citas.findById(18L)).thenReturn(Optional.of(cita));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarCita(18L, new CitaRequest(
                        LocalDate.now().minusDays(2),
                        LocalTime.of(10, 0),
                        "Servicio",
                        "NORMAL",
                        60,
                        null,
                        null)));

        assertEquals("No se puede programar una cita en una fecha pasada", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void actualizaEstadoManteniendoDatosDeLaCita() {
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic").build();
        Cita cita = cita(); cita.setId(18L); cita.setStatus("PENDING"); cita.setVehicle(vehicle);
        when(citas.findById(18L)).thenReturn(Optional.of(cita)); when(citas.save(cita)).thenReturn(cita);

        Map<String, Object> result = service().actualizarEstado(18L, "CONFIRMED");

        assertEquals("CONFIRMED", cita.getStatus()); assertEquals("CONFIRMED", result.get("status"));
        verify(auditoria).registrar(eq("STATUS"), eq("CITA"), eq(18L), contains("PENDING a CONFIRMED"));
        verify(notificaciones).notificarRol(anyList(), eq("CITAS"), eq("Cita confirmada"), anyString(), eq("/citas"));
    }

    @Test
    void permiteCambiarElEstadoAunqueLaFechaYaHayaPasado() {
        Cita cita = cita();
        cita.setId(30L);
        cita.setStatus("PENDING");
        cita.setAppointmentDate(LocalDate.now().minusDays(3));
        cita.setVehicle(Vehiculo.builder().id(7L).plate("ABC-123").build());
        when(citas.findById(30L)).thenReturn(Optional.of(cita));
        when(citas.save(cita)).thenReturn(cita);

        Map<String, Object> result = service().actualizarEstado(30L, "COMPLETED");

        assertEquals("COMPLETED", result.get("status"));
        verify(notificaciones, never()).notificarRol(anyList(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void rechazaUnEstadoDesconocido() {
        Cita cita = cita(); cita.setId(18L); cita.setStatus("PENDING");
        when(citas.findById(18L)).thenReturn(Optional.of(cita));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarEstado(18L, "INVALIDO"));

        assertEquals("Estado de cita no válido", error.getMessage());
        assertEquals("PENDING", cita.getStatus());
        verify(citas, never()).save(any());
    }

    @Test
    void filtraPorFechaYFallaParaCitaInexistente() {
        Cita cita = cita(); cita.setId(1L); cita.setStatus("PENDING");
        when(citas.findByAppointmentDate(LocalDate.of(2026, 11, 15))).thenReturn(List.of(cita));
        assertEquals(1, service().obtenerPorFecha(LocalDate.of(2026, 11, 15)).size());

        when(citas.findById(77L)).thenReturn(Optional.empty());
        assertEquals("Cita no encontrada", assertThrows(RuntimeException.class, () -> service().obtenerPorId(77L)).getMessage());
    }

    @Test
    void actualizaUnaCitaPendiente() {
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic").build();
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("PENDING");
        cita.setVehicle(vehicle);
        when(citas.findById(18L)).thenReturn(Optional.of(cita));
        when(citas.save(cita)).thenReturn(cita);

        CitaRequest cambios = new CitaRequest(
                MANANA.plusDays(1),
                LocalTime.of(15, 45),
                "Alineación y balanceo",
                "ALTA",
                90,
                "Revisar también la suspensión",
                null);

        Map<String, Object> result = service().actualizarCita(18L, cambios);

        assertEquals(MANANA.plusDays(1), cita.getAppointmentDate());
        assertEquals(LocalTime.of(15, 45), cita.getAppointmentTime());
        assertEquals("Alineación y balanceo", cita.getRequestedService());
        assertEquals("ALTA", cita.getPriority());
        assertEquals(90, cita.getEstimatedDurationMinutes());
        assertEquals(MANANA.plusDays(1).toString(), result.get("appointmentDate"));
        verify(auditoria).registrar(eq("UPDATE"), eq("CITA"), eq(18L), contains("ABC-123"));
    }

    @Test
    void noActualizaUnaCitaQueYaNoEstaPendiente() {
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("CONFIRMED");
        when(citas.findById(18L)).thenReturn(Optional.of(cita));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarCita(18L, solicitud("Mantenimiento")));

        assertEquals("Solo se pueden editar citas pendientes o en proceso", error.getMessage());
        verify(citas, never()).save(any());
    }

    @Test
    void eliminaUnaCitaPendiente() {
        Cita cita = cita();
        cita.setId(21L);
        cita.setStatus("PENDING");
        when(citas.findById(21L)).thenReturn(Optional.of(cita));

        service().eliminarCita(21L);

        verify(citas).delete(cita);
        verify(citas).flush();
        verify(auditoria).registrar(eq("DELETE"), eq("CITA"), eq(21L), contains("eliminada"));
    }

    @Test
    void noEliminaUnaCitaCompletada() {
        Cita cita = cita();
        cita.setId(22L);
        cita.setStatus("COMPLETED");
        when(citas.findById(22L)).thenReturn(Optional.of(cita));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().eliminarCita(22L));

        assertEquals("Solo se pueden eliminar citas pendientes o en proceso", error.getMessage());
        verify(citas, never()).delete(any(Cita.class));
    }

    @Test
    void noEliminaUnaCitaQueYaTieneOrdenDeTrabajo() {
        Cita cita = cita();
        cita.setId(23L);
        cita.setStatus("PENDING");
        when(citas.findById(23L)).thenReturn(Optional.of(cita));
        doThrow(new DataIntegrityViolationException("fk_cita_orden"))
                .when(citas).delete(cita);

        DuplicateResourceException error = assertThrows(DuplicateResourceException.class,
                () -> service().eliminarCita(23L));

        assertTrue(error.getMessage().contains("orden de trabajo"));
    }

    @Test
    void conservaLaPrioridadSiLaEdicionNoLaEnvia() {
        Cita cita = cita();
        cita.setId(18L);
        cita.setStatus("PENDING");
        cita.setPriority("URGENTE");
        when(citas.findById(18L)).thenReturn(Optional.of(cita));
        when(citas.save(cita)).thenReturn(cita);

        service().actualizarCita(18L, new CitaRequest(
                MANANA,
                LocalTime.of(10, 0),
                "Servicio",
                null,
                null,
                null,
                null));

        assertEquals("URGENTE", cita.getPriority());
    }

    private void prepararClienteYVehiculo() {
        Cliente cliente = Cliente.builder().id(3L).code("CLI-3")
                .firstName("Ana").lastName("López").documentNumber("74125896").build();
        Vehiculo vehicle = Vehiculo.builder().id(7L).plate("ABC-123").brand("Honda").model("Civic")
                .customer(cliente).build();
        when(clientes.findById(3L)).thenReturn(Optional.of(cliente));
        when(vehiculos.findById(7L)).thenReturn(Optional.of(vehicle));
    }

    private CitaRequest solicitud(String servicio) {
        return new CitaRequest(
                MANANA,
                LocalTime.of(9, 30),
                servicio,
                "NORMAL",
                60,
                "Primera visita",
                null);
    }

    private CitaRequest solicitudEn(LocalDate fecha, int hora, int minuto) {
        return new CitaRequest(
                fecha,
                LocalTime.of(hora, minuto),
                "Mantenimiento",
                "NORMAL",
                60,
                "Primera visita",
                null);
    }

    /** Construye una solicitud con el mecánico indicado. */
    private CitaRequest solicitudConMecanico(Long mechanicId) {
        return new CitaRequest(
                MANANA,
                LocalTime.of(9, 30),
                "Mantenimiento",
                "NORMAL",
                60,
                "Primera visita",
                mechanicId);
    }

    /** Construye un usuario activo con rol de mecánico. */
    private Usuario mecanico(Long id, String nombre, boolean activo) {
        return Usuario.builder()
                .id(id)
                .name(nombre)
                .lastName("Ruiz")
                .username("mecanico" + id)
                .email("mecanico" + id + "@taller.test")
                .password("secreto")
                .active(activo)
                .role(Rol.builder().id(4L).name("ROLE_MECHANIC").build())
                .build();
    }

    private Cita cita() {
        return Cita.builder().appointmentDate(MANANA).appointmentTime(LocalTime.of(9, 30))
                .requestedService("Mantenimiento").priority("NORMAL").observations("Primera visita").build();
    }
}
