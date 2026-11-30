package com.sigtm.backend.controller;

import com.sigtm.backend.dto.ActualizarRecepcionRequest;
import com.sigtm.backend.dto.RecepcionResponse;
import com.sigtm.backend.model.OrdenTrabajo;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.service.RecepcionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RecepcionController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(RecepcionControllerTest.MethodSecurityConfig.class)
class RecepcionControllerTest {

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecepcionService recepcionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @Test
    @DisplayName("GET /api/recepciones con RECEPCION:VER devuelve 200")
    @WithMockUser(authorities = "RECEPCION:VER")
    void listar_ok() throws Exception {
        RecepcionResponse respuesta = mock(RecepcionResponse.class);
        when(recepcionService.obtenerTodas()).thenReturn(List.of(respuesta));

        mockMvc.perform(get("/api/recepciones"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/recepciones sin permiso devuelve 403")
    @WithMockUser(authorities = {})
    void listar_sinPermiso_403() throws Exception {
        mockMvc.perform(get("/api/recepciones")).andExpect(status().isForbidden());
        verify(recepcionService, never()).obtenerTodas();
    }

    @Test
    @DisplayName("GET /api/recepciones/{id} con MI_TRABAJO:VER devuelve 200")
    @WithMockUser(authorities = "MI_TRABAJO:VER")
    void detalle_mecanico_ok() throws Exception {
        RecepcionResponse respuesta = mock(RecepcionResponse.class);
        when(recepcionService.obtenerPorId(7L)).thenReturn(respuesta);

        mockMvc.perform(get("/api/recepciones/7")).andExpect(status().isOk());
        verify(recepcionService).obtenerPorId(7L);
    }

    @Test
    @DisplayName("GET /api/recepciones/vehiculo/{id} sin permiso devuelve 403")
    @WithMockUser(authorities = {})
    void porVehiculo_sinPermiso_403() throws Exception {
        mockMvc.perform(get("/api/recepciones/vehiculo/3")).andExpect(status().isForbidden());
        verify(recepcionService, never()).obtenerPorVehiculo(3L);
    }

    @Test
    @DisplayName("POST /api/recepciones/{id}/emitir-orden con RECEPCION:CREAR devuelve 200")
    @WithMockUser(authorities = "RECEPCION:CREAR")
    void emitirOrden_ok() throws Exception {
        OrdenTrabajo orden = OrdenTrabajo.builder()
                .id(15L)
                .orderNumber("OT-000015")
                .build();
        when(recepcionService.emitirOrdenTrabajo(7L)).thenReturn(orden);

        mockMvc.perform(post("/api/recepciones/7/emitir-orden"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workOrderId").value(15))
                .andExpect(jsonPath("$.orderNumber").value("OT-000015"));
    }

    @Test
    @DisplayName("POST /api/recepciones/{id}/emitir-orden sin permiso devuelve 403")
    @WithMockUser(authorities = "RECEPCION:VER")
    void emitirOrden_sinPermiso_403() throws Exception {
        mockMvc.perform(post("/api/recepciones/7/emitir-orden"))
                .andExpect(status().isForbidden());
        verify(recepcionService, never()).emitirOrdenTrabajo(7L);
    }

    @Test
    @DisplayName("PUT /api/recepciones/{id} con RECEPCION:EDITAR devuelve 200")
    @WithMockUser(authorities = "RECEPCION:EDITAR")
    void actualizar_ok() throws Exception {
        RecepcionResponse respuesta = mock(RecepcionResponse.class);
        when(recepcionService.actualizar(eq(7L), any(ActualizarRecepcionRequest.class))).thenReturn(respuesta);

        mockMvc.perform(put("/api/recepciones/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mileage": 45200,
                                  "fuelLevel": "1/2",
                                  "exteriorState": "Sin golpes",
                                  "generalState": "Operativo",
                                  "accessories": ["Gata", "Triángulo"],
                                  "customerSymptoms": "Ruido al frenar",
                                  "observations": "Revisar frenos"
                                }
                                """))
                .andExpect(status().isOk());

        verify(recepcionService).actualizar(eq(7L), any(ActualizarRecepcionRequest.class));
    }

    @Test
    @DisplayName("PUT /api/recepciones/{id} sin RECEPCION:EDITAR devuelve 403")
    @WithMockUser(authorities = "RECEPCION:VER")
    void actualizar_sinPermiso_403() throws Exception {
        mockMvc.perform(put("/api/recepciones/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mileage\": 45200}"))
                .andExpect(status().isForbidden());

        verify(recepcionService, never()).actualizar(eq(7L), any(ActualizarRecepcionRequest.class));
    }

    @Test
    @DisplayName("PATCH /api/recepciones/{id}/anular con RECEPCION:CAMBIAR_ESTADO devuelve 200")
    @WithMockUser(authorities = "RECEPCION:CAMBIAR_ESTADO")
    void anular_ok() throws Exception {
        RecepcionResponse respuesta = mock(RecepcionResponse.class);
        when(recepcionService.anular(7L)).thenReturn(respuesta);

        mockMvc.perform(patch("/api/recepciones/7/anular"))
                .andExpect(status().isOk());

        verify(recepcionService).anular(7L);
    }

    @Test
    @DisplayName("PATCH /api/recepciones/{id}/anular sin permiso devuelve 403")
    @WithMockUser(authorities = "RECEPCION:EDITAR")
    void anular_sinPermiso_403() throws Exception {
        mockMvc.perform(patch("/api/recepciones/7/anular"))
                .andExpect(status().isForbidden());

        verify(recepcionService, never()).anular(7L);
    }

    @Test
    @DisplayName("PATCH /api/recepciones/{id}/entregar con RECEPCION:CAMBIAR_ESTADO devuelve 200")
    @WithMockUser(authorities = "RECEPCION:CAMBIAR_ESTADO")
    void entregar_ok() throws Exception {
        RecepcionResponse respuesta = mock(RecepcionResponse.class);
        when(respuesta.status()).thenReturn("ENTREGADO");
        when(recepcionService.entregar(7L)).thenReturn(respuesta);

        mockMvc.perform(patch("/api/recepciones/7/entregar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENTREGADO"));

        verify(recepcionService).entregar(7L);
    }

    @Test
    @DisplayName("PATCH /api/recepciones/{id}/entregar sin permiso devuelve 403")
    @WithMockUser(authorities = "RECEPCION:EDITAR")
    void entregar_sinPermiso_403() throws Exception {
        mockMvc.perform(patch("/api/recepciones/7/entregar"))
                .andExpect(status().isForbidden());

        verify(recepcionService, never()).entregar(7L);
    }
}
