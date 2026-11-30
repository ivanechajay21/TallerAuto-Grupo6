package com.sigtm.backend.controller;

import com.sigtm.backend.dto.ComprasResponses;
import com.sigtm.backend.exception.BusinessConflictException;
import com.sigtm.backend.exception.GlobalExceptionHandler;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.service.PlanificacionAbastecimientoService;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PlanificacionAbastecimientoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({PlanificacionAbastecimientoControllerTest.MethodSecurityConfig.class, GlobalExceptionHandler.class})
class PlanificacionAbastecimientoControllerTest {

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlanificacionAbastecimientoService service;

    @Test
    @DisplayName("GET /api/planificacion-abastecimiento/pronosticos devuelve 200")
    @WithMockUser(authorities = "COMPRAS:VER")
    void pronosticos_ok() throws Exception {
        when(service.listarPronosticosDto("2026-11")).thenReturn(List.of());

        mockMvc.perform(get("/api/planificacion-abastecimiento/pronosticos").param("period", "2026-11"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("DELETE /api/planificacion-abastecimiento/pronosticos/{id} elimina el pronóstico")
    @WithMockUser(authorities = "COMPRAS:EDITAR")
    void eliminarPronostico_ok() throws Exception {
        mockMvc.perform(delete("/api/planificacion-abastecimiento/pronosticos/9"))
                .andExpect(status().isNoContent());

        verify(service).eliminarPronostico(9L);
    }

    @Test
    @DisplayName("DELETE /api/planificacion-abastecimiento/pronosticos/{id} inexistente devuelve 404")
    @WithMockUser(authorities = "COMPRAS:EDITAR")
    void eliminarPronostico_inexistente_404() throws Exception {
        doThrow(new ResourceNotFoundException("Pronóstico de demanda no encontrado"))
                .when(service).eliminarPronostico(99L);

        mockMvc.perform(delete("/api/planificacion-abastecimiento/pronosticos/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/planificacion-abastecimiento/pronosticos/{id} sin COMPRAS:EDITAR devuelve 403")
    @WithMockUser(authorities = "COMPRAS:VER")
    void eliminarPronostico_sinPermiso_403() throws Exception {
        mockMvc.perform(delete("/api/planificacion-abastecimiento/pronosticos/9"))
                .andExpect(status().isForbidden());

        verify(service, never()).eliminarPronostico(any());
    }

    @Test
    @DisplayName("GET /api/planificacion-abastecimiento/planes devuelve 200")
    @WithMockUser(authorities = "COMPRAS:VER")
    void planes_ok() throws Exception {
        when(service.listarPlanesDto()).thenReturn(List.of());

        mockMvc.perform(get("/api/planificacion-abastecimiento/planes")).andExpect(status().isOk());
        verify(service).listarPlanesDto();
    }

    @Test
    @DisplayName("GET /api/planificacion-abastecimiento/planes/{id} devuelve 200")
    @WithMockUser(authorities = "COMPRAS:VER")
    void plan_ok() throws Exception {
        when(service.obtenerPlanDto(5L)).thenReturn(mock(ComprasResponses.PlanCompraResponse.class));

        mockMvc.perform(get("/api/planificacion-abastecimiento/planes/5")).andExpect(status().isOk());
        verify(service).obtenerPlanDto(5L);
    }

    @Test
    @DisplayName("GET /api/planificacion-abastecimiento/planes sin permiso devuelve 403")
    @WithMockUser(authorities = {})
    void planes_sinPermiso_403() throws Exception {
        mockMvc.perform(get("/api/planificacion-abastecimiento/planes")).andExpect(status().isForbidden());
        verify(service, never()).listarPlanesDto();
    }

    @Test
    @DisplayName("POST /api/planificacion-abastecimiento/planes/generar devuelve 200")
    @WithMockUser(authorities = "COMPRAS:EDITAR")
    void generar_ok() throws Exception {
        when(service.generarDesdePronosticosDto("2026-11", "Reposición"))
                .thenReturn(mock(ComprasResponses.PlanCompraResponse.class));

        mockMvc.perform(post("/api/planificacion-abastecimiento/planes/generar")
                        .param("period", "2026-11")
                        .param("notes", "Reposición"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/planificacion-abastecimiento/planes/generar sin permiso devuelve 403")
    @WithMockUser(authorities = "COMPRAS:VER")
    void generar_sinPermiso_403() throws Exception {
        mockMvc.perform(post("/api/planificacion-abastecimiento/planes/generar").param("period", "2026-11"))
                .andExpect(status().isForbidden());

        verify(service, never()).generarDesdePronosticosDto(any(), any());
    }

    @Test
    @DisplayName("PUT /api/planificacion-abastecimiento/planes/{id} actualiza un borrador")
    @WithMockUser(authorities = "COMPRAS:EDITAR")
    void actualizarPlan_ok() throws Exception {
        when(service.actualizarPlanDto(eq(5L), any())).thenReturn(mock(ComprasResponses.PlanCompraResponse.class));

        mockMvc.perform(put("/api/planificacion-abastecimiento/planes/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"period\":\"2026-11\",\"notes\":\"Ajuste\",\"items\":[{\"productId\":1,\"suggestedQuantity\":4}]}"))
                .andExpect(status().isOk());

        verify(service).actualizarPlanDto(eq(5L), any());
    }

    @Test
    @DisplayName("PUT /api/planificacion-abastecimiento/planes/{id} fuera de BORRADOR devuelve 400")
    @WithMockUser(authorities = "COMPRAS:EDITAR")
    void actualizarPlan_fueraDeBorrador_400() throws Exception {
        when(service.actualizarPlanDto(eq(5L), any()))
                .thenThrow(new IllegalArgumentException("Solo se puede editar un plan en estado BORRADOR"));

        mockMvc.perform(put("/api/planificacion-abastecimiento/planes/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"period\":\"2026-11\",\"items\":[{\"productId\":1,\"suggestedQuantity\":4}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT /api/planificacion-abastecimiento/planes/{id} sin COMPRAS:EDITAR devuelve 403")
    @WithMockUser(authorities = "COMPRAS:VER")
    void actualizarPlan_sinPermiso_403() throws Exception {
        mockMvc.perform(put("/api/planificacion-abastecimiento/planes/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"period\":\"2026-11\",\"items\":[{\"productId\":1,\"suggestedQuantity\":4}]}"))
                .andExpect(status().isForbidden());

        verify(service, never()).actualizarPlanDto(any(), any());
    }

    @Test
    @DisplayName("DELETE /api/planificacion-abastecimiento/planes/{id} elimina un borrador")
    @WithMockUser(authorities = "COMPRAS:EDITAR")
    void eliminarPlan_ok() throws Exception {
        mockMvc.perform(delete("/api/planificacion-abastecimiento/planes/5"))
                .andExpect(status().isNoContent());

        verify(service).eliminarPlan(5L);
    }

    @Test
    @DisplayName("DELETE /api/planificacion-abastecimiento/planes/{id} con solicitud devuelve 409")
    @WithMockUser(authorities = "COMPRAS:EDITAR")
    void eliminarPlan_conSolicitud_409() throws Exception {
        doThrow(new BusinessConflictException("El plan ya tiene una solicitud de compra asociada"))
                .when(service).eliminarPlan(5L);

        mockMvc.perform(delete("/api/planificacion-abastecimiento/planes/5"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("DELETE /api/planificacion-abastecimiento/planes/{id} sin COMPRAS:EDITAR devuelve 403")
    @WithMockUser(authorities = "COMPRAS:VER")
    void eliminarPlan_sinPermiso_403() throws Exception {
        mockMvc.perform(delete("/api/planificacion-abastecimiento/planes/5"))
                .andExpect(status().isForbidden());

        verify(service, never()).eliminarPlan(any());
    }
}
