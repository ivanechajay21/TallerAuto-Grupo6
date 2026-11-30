package com.sigtm.backend.service;

import com.sigtm.backend.dto.ActualizarRecepcionRequest;
import com.sigtm.backend.dto.RecepcionResponse;
import com.sigtm.backend.model.OrdenTrabajo;
import com.sigtm.backend.model.RecepcionVehiculo;
import com.sigtm.backend.model.Vehiculo;
import com.sigtm.backend.repository.CitaRepository;
import com.sigtm.backend.repository.OrdenTrabajoRepository;
import com.sigtm.backend.repository.RecepcionVehiculoRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.repository.VehiculoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de la edición y anulación de recepciones de vehículo.
 *
 * <p>Verifican la actualización parcial de los datos de inspección, el registro de
 * auditoría, la anulación con estado {@code ANULADA}, su idempotencia, la entrega del
 * vehículo cuando la orden ya está cerrada y el bloqueo de las operaciones cuando la
 * recepción ya tiene una orden de trabajo.</p>
 */
@ExtendWith(MockitoExtension.class)
class RecepcionServiceTest {

    @Mock private RecepcionVehiculoRepository recepcionRepository;
    @Mock private VehiculoRepository vehiculoRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private OrdenTrabajoRepository ordenTrabajoRepository;
    @Mock private CitaRepository citaRepository;
    @Mock private StorageService storageService;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private NotificacionService notificacionService;
    @Mock private AuditoriaService auditoriaService;

    private RecepcionService crearServicio() {
        return new RecepcionService(recepcionRepository, vehiculoRepository, usuarioRepository,
                ordenTrabajoRepository, citaRepository, storageService, codeGeneratorService,
                notificacionService, auditoriaService);
    }

    private RecepcionVehiculo recepcion(String status, OrdenTrabajo orden) {
        Vehiculo vehiculo = Vehiculo.builder()
                .id(3L)
                .plate("ABC-123")
                .brand("Toyota")
                .model("Corolla")
                .build();
        return RecepcionVehiculo.builder()
                .id(1L)
                .code("REC-000001")
                .vehicle(vehiculo)
                .workOrder(orden)
                .receptionDate(LocalDateTime.now())
                .mileage(1000)
                .fuelLevel("1/2")
                .exteriorState("Sin golpes")
                .generalState("Operativo")
                .accessories("Gata")
                .customerSymptoms("Ruido al frenar")
                .observations("Revisar frenos")
                .status(status)
                .damages(new ArrayList<>())
                .photos(new ArrayList<>())
                .build();
    }

    @Test
    @DisplayName("Actualiza solo los campos enviados y registra auditoría UPDATE")
    void actualizar_actualizaCamposYAudita() {
        RecepcionVehiculo original = recepcion("RECIBIDO", null);
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(original));
        when(recepcionRepository.save(any(RecepcionVehiculo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ActualizarRecepcionRequest solicitud = new ActualizarRecepcionRequest(
                45200, "3/4", "Con rasguño leve", null,
                List.of("Gata", "Triángulo"), "Vibra al frenar", null);

        RecepcionResponse respuesta = crearServicio().actualizar(1L, solicitud);

        assertEquals(45200, original.getMileage());
        assertEquals("3/4", original.getFuelLevel());
        assertEquals("Con rasguño leve", original.getExteriorState());
        // Los campos no enviados (null) conservan su valor actual.
        assertEquals("Operativo", original.getGeneralState());
        assertEquals("Revisar frenos", original.getObservations());
        assertEquals("Gata, Triángulo", original.getAccessories());
        assertEquals(List.of("Gata", "Triángulo"), respuesta.accessories());
        verify(auditoriaService).registrar(eq("UPDATE"), eq("RECEPCION"), eq(1L), contains("REC-000001"));
    }

    @Test
    @DisplayName("Una lista vacía de accesorios limpia el campo")
    void actualizar_listaVaciaBorraAccesorios() {
        RecepcionVehiculo original = recepcion("RECIBIDO", null);
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(original));
        when(recepcionRepository.save(any(RecepcionVehiculo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ActualizarRecepcionRequest solicitud = new ActualizarRecepcionRequest(
                null, null, null, null, List.of(), null, null);

        RecepcionResponse respuesta = crearServicio().actualizar(1L, solicitud);

        assertNull(original.getAccessories());
        assertEquals(List.of(), respuesta.accessories());
    }

    @Test
    @DisplayName("No permite editar una recepción con orden de trabajo")
    void actualizar_conOrden_lanzaExcepcion() {
        OrdenTrabajo orden = OrdenTrabajo.builder().id(9L).orderNumber("OT-000009").build();
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(recepcion("CON_ORDEN", orden)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> crearServicio().actualizar(1L, new ActualizarRecepcionRequest(
                        2000, null, null, null, null, null, null)));

        assertEquals("No se puede editar una recepción que ya tiene una orden de trabajo emitida",
                error.getMessage());
        verify(recepcionRepository, never()).save(any(RecepcionVehiculo.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    @DisplayName("Anula una recepción abierta y registra auditoría STATUS")
    void anular_cambiaEstadoYAudita() {
        RecepcionVehiculo original = recepcion("RECIBIDO", null);
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(original));
        when(recepcionRepository.save(any(RecepcionVehiculo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RecepcionResponse respuesta = crearServicio().anular(1L);

        assertEquals("ANULADA", original.getStatus());
        assertEquals("ANULADA", respuesta.status());
        verify(auditoriaService).registrar(eq("STATUS"), eq("RECEPCION"), eq(1L), contains("Anulación"));
    }

    @Test
    @DisplayName("Anular una recepción ya anulada es idempotente y no audita de nuevo")
    void anular_yaAnulada_esIdempotente() {
        RecepcionVehiculo original = recepcion("ANULADA", null);
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(original));

        RecepcionResponse respuesta = crearServicio().anular(1L);

        assertEquals("ANULADA", respuesta.status());
        verify(recepcionRepository, never()).save(any(RecepcionVehiculo.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    @DisplayName("No permite emitir una orden para una recepción anulada")
    void emitirOrden_anulada_lanzaExcepcion() {
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(recepcion("ANULADA", null)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> crearServicio().emitirOrdenTrabajo(1L));

        assertEquals("No se puede emitir una orden de trabajo para una recepción anulada",
                error.getMessage());
        verify(ordenTrabajoRepository, never()).save(any(OrdenTrabajo.class));
        verifyNoInteractions(notificacionService);
    }

    @Test
    @DisplayName("No permite anular una recepción con orden de trabajo")
    void anular_conOrden_lanzaExcepcion() {
        OrdenTrabajo orden = OrdenTrabajo.builder().id(9L).orderNumber("OT-000009").build();
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(recepcion("CON_ORDEN", orden)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> crearServicio().anular(1L));

        assertEquals("No se puede anular una recepción que ya tiene una orden de trabajo emitida",
                error.getMessage());
        verify(recepcionRepository, never()).save(any(RecepcionVehiculo.class));
        verifyNoInteractions(auditoriaService);
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "entrega con orden {0}")
    @org.junit.jupiter.params.provider.ValueSource(strings = {"LISTO_PARA_ENTREGA", "FINALIZADO", "ENTREGADO"})
    @DisplayName("Entrega la recepción cuando la orden está lista, finalizada o entregada")
    void entregar_ordenCerrada_cambiaEstadoYAudita(String estadoOrden) {
        OrdenTrabajo orden = OrdenTrabajo.builder()
                .id(9L)
                .orderNumber("OT-000009")
                .status(estadoOrden)
                .build();
        RecepcionVehiculo original = recepcion("CON_ORDEN", orden);
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(original));
        when(recepcionRepository.save(any(RecepcionVehiculo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RecepcionResponse respuesta = crearServicio().entregar(1L);

        assertEquals("ENTREGADO", original.getStatus());
        assertEquals("ENTREGADO", respuesta.status());
        verify(recepcionRepository).save(original);
        verify(auditoriaService).registrar(eq("STATUS"), eq("RECEPCION"), eq(1L),
                contains("Entrega de la recepción REC-000001"));
    }

    @Test
    @DisplayName("Entregar una recepción ya entregada es idempotente y no audita de nuevo")
    void entregar_yaEntregada_esIdempotente() {
        RecepcionVehiculo original = recepcion("ENTREGADO", null);
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(original));

        RecepcionResponse respuesta = crearServicio().entregar(1L);

        assertEquals("ENTREGADO", respuesta.status());
        verify(recepcionRepository, never()).save(any(RecepcionVehiculo.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    @DisplayName("No permite entregar una recepción que aún está RECIBIDO")
    void entregar_recibido_lanzaExcepcion() {
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(recepcion("RECIBIDO", null)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> crearServicio().entregar(1L));

        assertTrue(error.getMessage().contains("CON_ORDEN"));
        verify(recepcionRepository, never()).save(any(RecepcionVehiculo.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    @DisplayName("No permite entregar si la orden enlazada aún no está cerrada")
    void entregar_ordenEnReparacion_lanzaExcepcion() {
        OrdenTrabajo orden = OrdenTrabajo.builder()
                .id(9L)
                .orderNumber("OT-000009")
                .status("EN_REPARACION")
                .build();
        when(recepcionRepository.findById(1L))
                .thenReturn(Optional.of(recepcion("CON_ORDEN", orden)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> crearServicio().entregar(1L));

        assertTrue(error.getMessage().contains("FINALIZADO o ENTREGADO"));
        verify(recepcionRepository, never()).save(any(RecepcionVehiculo.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    @DisplayName("No permite entregar una recepción CON_ORDEN sin orden enlazada")
    void entregar_sinOrden_lanzaExcepcion() {
        when(recepcionRepository.findById(1L)).thenReturn(Optional.of(recepcion("CON_ORDEN", null)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> crearServicio().entregar(1L));

        assertTrue(error.getMessage().contains("no tiene una orden de trabajo enlazada"));
        verify(recepcionRepository, never()).save(any(RecepcionVehiculo.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    @DisplayName("Entregar una recepción inexistente devuelve recurso no encontrado")
    void entregar_inexistente_lanzaNoEncontrado() {
        when(recepcionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(com.sigtm.backend.exception.ResourceNotFoundException.class,
                () -> crearServicio().entregar(99L));
    }
}
