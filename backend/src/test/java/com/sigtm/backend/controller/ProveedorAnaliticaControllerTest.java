package com.sigtm.backend.controller;

import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.EvaluacionProveedor;
import com.sigtm.backend.model.PrecioProveedor;
import com.sigtm.backend.service.ProveedorAnaliticaService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ProveedorAnaliticaController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ProveedorAnaliticaControllerTest.MethodSecurityConfig.class)
class ProveedorAnaliticaControllerTest {

    private static final String EVALUACION =
            "{\"evaluationDate\":\"2026-11-15\",\"qualityScore\":4,\"deliveryScore\":5,"
                    + "\"serviceScore\":3,\"notes\":\"Entrega puntual\"}";

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProveedorAnaliticaService service;

    @Test
    @DisplayName("GET /api/abastecimiento/productos/{id}/ofertas devuelve 200")
    @WithMockUser(authorities = "COMPRAS:VER")
    void ofertas_ok() throws Exception {
        when(service.ofertas(4L)).thenReturn(List.of(mock(PrecioProveedor.class)));

        mockMvc.perform(get("/api/abastecimiento/productos/4/ofertas")).andExpect(status().isOk());
        verify(service).ofertas(4L);
    }

    @Test
    @DisplayName("GET /api/abastecimiento/proveedores/{id}/evaluaciones devuelve 200")
    @WithMockUser(authorities = "COMPRAS:VER")
    void evaluaciones_ok() throws Exception {
        when(service.evaluaciones(2L)).thenReturn(List.of(mock(EvaluacionProveedor.class)));

        mockMvc.perform(get("/api/abastecimiento/proveedores/2/evaluaciones")).andExpect(status().isOk());
        verify(service).evaluaciones(2L);
    }

    @Test
    @DisplayName("GET /api/abastecimiento/productos/{id}/ofertas sin permiso devuelve 403")
    @WithMockUser(authorities = {})
    void ofertas_sinPermiso_403() throws Exception {
        mockMvc.perform(get("/api/abastecimiento/productos/4/ofertas")).andExpect(status().isForbidden());
        verify(service, never()).ofertas(4L);
    }

    @Test
    @DisplayName("PUT /api/abastecimiento/proveedores/{id}/evaluaciones/{evaluacion} devuelve 200")
    @WithMockUser(authorities = "COMPRAS:APROBAR")
    void actualizarEvaluacion_ok() throws Exception {
        when(service.actualizarEvaluacion(eq(2L), eq(8L), any()))
                .thenReturn(mock(EvaluacionProveedor.class));

        mockMvc.perform(put("/api/abastecimiento/proveedores/2/evaluaciones/8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EVALUACION))
                .andExpect(status().isOk());

        verify(service).actualizarEvaluacion(eq(2L), eq(8L), any());
    }

    @Test
    @DisplayName("PUT evaluación sin COMPRAS:APROBAR devuelve 403")
    @WithMockUser(authorities = "COMPRAS:VER")
    void actualizarEvaluacion_sinPermiso_403() throws Exception {
        mockMvc.perform(put("/api/abastecimiento/proveedores/2/evaluaciones/8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EVALUACION))
                .andExpect(status().isForbidden());

        verify(service, never()).actualizarEvaluacion(any(), any(), any());
    }

    @Test
    @DisplayName("PUT evaluación inexistente devuelve 404")
    @WithMockUser(authorities = "COMPRAS:APROBAR")
    void actualizarEvaluacion_inexistente_404() throws Exception {
        when(service.actualizarEvaluacion(eq(2L), eq(99L), any()))
                .thenThrow(new ResourceNotFoundException("Evaluación no encontrada"));

        mockMvc.perform(put("/api/abastecimiento/proveedores/2/evaluaciones/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EVALUACION))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/abastecimiento/proveedores/{id}/evaluaciones/{evaluacion} devuelve 204")
    @WithMockUser(authorities = "COMPRAS:APROBAR")
    void eliminarEvaluacion_ok() throws Exception {
        mockMvc.perform(delete("/api/abastecimiento/proveedores/2/evaluaciones/8"))
                .andExpect(status().isNoContent());

        verify(service).eliminarEvaluacion(2L, 8L);
    }

    @Test
    @DisplayName("DELETE evaluación sin COMPRAS:APROBAR devuelve 403")
    @WithMockUser(authorities = "COMPRAS:VER")
    void eliminarEvaluacion_sinPermiso_403() throws Exception {
        mockMvc.perform(delete("/api/abastecimiento/proveedores/2/evaluaciones/8"))
                .andExpect(status().isForbidden());

        verify(service, never()).eliminarEvaluacion(any(), any());
    }

    @Test
    @DisplayName("DELETE evaluación inexistente devuelve 404")
    @WithMockUser(authorities = "COMPRAS:APROBAR")
    void eliminarEvaluacion_inexistente_404() throws Exception {
        doThrow(new ResourceNotFoundException("Evaluación no encontrada"))
                .when(service).eliminarEvaluacion(2L, 99L);

        mockMvc.perform(delete("/api/abastecimiento/proveedores/2/evaluaciones/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/abastecimiento/proveedores/{id}/productos/{producto}/precio devuelve 204")
    @WithMockUser(authorities = "COMPRAS:APROBAR")
    void eliminarPrecio_ok() throws Exception {
        mockMvc.perform(delete("/api/abastecimiento/proveedores/2/productos/4/precio"))
                .andExpect(status().isNoContent());

        verify(service).eliminarPrecio(2L, 4L);
    }

    @Test
    @DisplayName("DELETE precio sin COMPRAS:APROBAR devuelve 403")
    @WithMockUser(authorities = "COMPRAS:VER")
    void eliminarPrecio_sinPermiso_403() throws Exception {
        mockMvc.perform(delete("/api/abastecimiento/proveedores/2/productos/4/precio"))
                .andExpect(status().isForbidden());

        verify(service, never()).eliminarPrecio(any(), any());
    }

    @Test
    @DisplayName("DELETE precio inexistente devuelve 404")
    @WithMockUser(authorities = "COMPRAS:APROBAR")
    void eliminarPrecio_inexistente_404() throws Exception {
        doThrow(new ResourceNotFoundException("Precio no encontrado"))
                .when(service).eliminarPrecio(2L, 99L);

        mockMvc.perform(delete("/api/abastecimiento/proveedores/2/productos/99/precio"))
                .andExpect(status().isNotFound());
    }
}
