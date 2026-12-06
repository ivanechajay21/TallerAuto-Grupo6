package com.sigtm.backend.controller;

import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.service.RegistroService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pruebas de los endpoints públicos de autoregistro y verificación. */
@WebMvcTest(controllers = RegistroController.class)
@AutoConfigureMockMvc(addFilters = false)
class RegistroControllerTest {

    private static final String REGISTRO_VALIDO = """
            {
              "name": "Juan",
              "lastName": "Perez",
              "username": "juan",
              "email": "juan@example.com",
              "phone": "999888777",
              "password": "ClaveSegura1!",
              "roleName": "ROLE_MECHANIC"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegistroService registroService;

    @Test
    @DisplayName("POST /api/autenticacion/registro crea la cuenta y pide verificar el correo")
    void registro_ok() throws Exception {
        when(registroService.registrar(any(), any()))
                .thenReturn(new RegistroService.RegistroResultado("juan@example.com", true));

        mockMvc.perform(post("/api/autenticacion/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTRO_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("juan@example.com"))
                .andExpect(jsonPath("$.correoEnviado").value(true))
                .andExpect(jsonPath("$.message", containsString("Revisa tu correo")));
    }

    @Test
    @DisplayName("POST /api/autenticacion/registro avisa si el correo no pudo enviarse")
    void registro_sinCorreo_avisa() throws Exception {
        when(registroService.registrar(any(), any()))
                .thenReturn(new RegistroService.RegistroResultado("juan@example.com", false));

        mockMvc.perform(post("/api/autenticacion/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTRO_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correoEnviado").value(false))
                .andExpect(jsonPath("$.message", containsString("no se pudo enviar")));
    }

    @Test
    @DisplayName("una contraseña corta devuelve 400 sin llamar al servicio")
    void registro_passwordCorta_400() throws Exception {
        String invalido = REGISTRO_VALIDO.replace("ClaveSegura1!", "corta");

        mockMvc.perform(post("/api/autenticacion/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalido))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("un correo duplicado devuelve 409")
    void registro_duplicado_409() throws Exception {
        when(registroService.registrar(any(), any()))
                .thenThrow(new DuplicateResourceException("El correo ya está registrado"));

        mockMvc.perform(post("/api/autenticacion/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTRO_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("correo")));
    }

    @Test
    @DisplayName("POST /api/autenticacion/verificar-cuenta confirma el correo")
    void verificar_ok() throws Exception {
        mockMvc.perform(post("/api/autenticacion/verificar-cuenta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", containsString("Correo verificado")));

        verify(registroService).verificar("abc123");
    }
}
