package com.sigtm.backend.controller;

import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.service.RolService;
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
import java.util.Map;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la capa web (MVC) de {@link RolController}.
 *
 * <p>Valida el contrato HTTP y la <strong>autorización por permiso</strong>: la consulta
 * exige {@code ROLES:VER}, mientras que cada operación de escritura exige su propio
 * permiso ({@code ROLES:CREAR}, {@code ROLES:EDITAR}, {@code ROLES:ELIMINAR} y
 * {@code ROLES:ASIGNAR}). Un usuario autenticado sin el permiso correspondiente recibe
 * 403 (traducido por {@code GlobalExceptionHandler}).</p>
 */
@WebMvcTest(controllers = RolController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(RolControllerTest.MethodSecurityConfig.class)
class RolControllerTest {

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RolService rolService;

    private static final String JSON_ROL = "{\"name\":\"Supervisor\",\"description\":\"Equipo\"}";

    // ---------------------------------------------------------------------
    // Lectura (ROLES:VER)
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/roles con ROLES:VER devuelve 200")
    @WithMockUser(authorities = "ROLES:VER")
    void listar_ok() throws Exception {
        when(rolService.obtenerTodos()).thenReturn(List.of(Map.of("id", 1, "name", "ROLE_ADMIN")));

        mockMvc.perform(get("/api/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("ROLE_ADMIN"));
    }

    @Test
    @DisplayName("GET /api/roles sin ROLES:VER devuelve 403")
    @WithMockUser(authorities = {})
    void listar_sinPermiso_403() throws Exception {
        mockMvc.perform(get("/api/roles")).andExpect(status().isForbidden());
        verify(rolService, never()).obtenerTodos();
    }

    // ---------------------------------------------------------------------
    // Crear (ROLES:CREAR)
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("POST /api/roles con ROLES:CREAR crea el rol (200)")
    @WithMockUser(authorities = "ROLES:CREAR")
    void crear_conPermiso_ok() throws Exception {
        when(rolService.crearRol("Supervisor", "Equipo")).thenReturn(Map.of("name", "SUPERVISOR"));

        mockMvc.perform(post("/api/roles").contentType(MediaType.APPLICATION_JSON).content(JSON_ROL))
                .andExpect(status().isOk());

        verify(rolService).crearRol("Supervisor", "Equipo");
    }

    @Test
    @DisplayName("POST /api/roles sin ROLES:CREAR devuelve 403")
    @WithMockUser(authorities = "ROLES:VER")
    void crear_sinPermiso_403() throws Exception {
        mockMvc.perform(post("/api/roles").contentType(MediaType.APPLICATION_JSON).content(JSON_ROL))
                .andExpect(status().isForbidden());

        verify(rolService, never()).crearRol(any(), any());
    }

    // ---------------------------------------------------------------------
    // Actualizar (ROLES:EDITAR)
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("PUT /api/roles/{id} con ROLES:EDITAR actualiza (200)")
    @WithMockUser(authorities = "ROLES:EDITAR")
    void actualizar_conPermiso_ok() throws Exception {
        when(rolService.actualizarRol(eq(5L), eq("Nuevo"), any())).thenReturn(Map.of("name", "NUEVO"));

        mockMvc.perform(put("/api/roles/5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nuevo\"}"))
                .andExpect(status().isOk());

        verify(rolService).actualizarRol(eq(5L), eq("Nuevo"), any());
    }

    @Test
    @DisplayName("PUT /api/roles/{id} inexistente con ROLES:EDITAR devuelve 404")
    @WithMockUser(authorities = "ROLES:EDITAR")
    void actualizar_noExiste_404() throws Exception {
        when(rolService.actualizarRol(eq(99L), any(), any()))
                .thenThrow(new ResourceNotFoundException("Rol no encontrado"));

        mockMvc.perform(put("/api/roles/99").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /api/roles/{id} sin ROLES:EDITAR devuelve 403")
    @WithMockUser(authorities = "ROLES:VER")
    void actualizar_sinPermiso_403() throws Exception {
        mockMvc.perform(put("/api/roles/5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nuevo\"}"))
                .andExpect(status().isForbidden());

        verify(rolService, never()).actualizarRol(any(), any(), any());
    }

    // ---------------------------------------------------------------------
    // Eliminar (ROLES:ELIMINAR)
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("DELETE /api/roles/{id} con ROLES:ELIMINAR devuelve 204")
    @WithMockUser(authorities = "ROLES:ELIMINAR")
    void eliminar_conPermiso_204() throws Exception {
        mockMvc.perform(delete("/api/roles/9")).andExpect(status().isNoContent());
        verify(rolService).eliminarRol(9L);
    }

    @Test
    @DisplayName("DELETE /api/roles/{id} sin ROLES:ELIMINAR devuelve 403")
    @WithMockUser(authorities = "ROLES:VER")
    void eliminar_sinPermiso_403() throws Exception {
        mockMvc.perform(delete("/api/roles/9")).andExpect(status().isForbidden());
        verify(rolService, never()).eliminarRol(anyLong());
    }

    // ---------------------------------------------------------------------
    // Asignar permisos (ROLES:ASIGNAR)
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("PUT /api/roles/{id}/permisos con ROLES:ASIGNAR asigna permisos (200)")
    @WithMockUser(authorities = "ROLES:ASIGNAR")
    void asignarPermisos_conPermiso_ok() throws Exception {
        when(rolService.asignarPermisos(eq(1L), anySet())).thenReturn(Map.of("id", 1));

        mockMvc.perform(put("/api/roles/1/permisos").contentType(MediaType.APPLICATION_JSON)
                        .content("[\"CLIENTES:VER\"]"))
                .andExpect(status().isOk());

        verify(rolService).asignarPermisos(eq(1L), eq(Set.of("CLIENTES:VER")));
    }

    @Test
    @DisplayName("PUT /api/roles/{id}/permisos sin ROLES:ASIGNAR devuelve 403")
    @WithMockUser(authorities = "ROLES:VER")
    void asignarPermisos_sinPermiso_403() throws Exception {
        mockMvc.perform(put("/api/roles/1/permisos").contentType(MediaType.APPLICATION_JSON)
                        .content("[\"CLIENTES:VER\"]"))
                .andExpect(status().isForbidden());

        verify(rolService, never()).asignarPermisos(any(), any());
    }
}
