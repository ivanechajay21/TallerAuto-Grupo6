package com.sigtm.backend.service;

import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.Rol;
import com.sigtm.backend.model.Usuario;
import com.sigtm.backend.repository.RolRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de la baja lógica de usuarios en {@link UsuarioService}.
 *
 * <p>La baja nunca elimina la fila: solo marca la cuenta como inactiva. Estas
 * pruebas cubren la idempotencia, la prohibición de la autobaja, la protección
 * del último administrador activo, la regla de que solo un administrador puede
 * dar de baja a otro y el registro en la auditoría.</p>
 */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceEliminarLogicoTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private RolRepository rolRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuditoriaService auditoriaService;
    @Mock private PresenceService presenceService;
    @Mock private NotificacionService notificacionService;

    @InjectMocks private UsuarioService usuarioService;

    private Rol rol(Long id, String name) {
        return Rol.builder().id(id).name(name).build();
    }

    private Usuario usuario(Long id, String username, Rol rol, boolean active) {
        return Usuario.builder()
                .id(id)
                .name("Usuario")
                .lastName("Prueba")
                .username(username)
                .email(username + "@sigtm.test")
                .password("$2a$10$hash")
                .role(rol)
                .active(active)
                .tokenVersion(0)
                .build();
    }

    @Test
    @DisplayName("un administrador da de baja lógica a un usuario normal")
    void eliminarLogico_usuarioNormal_ok() {
        Rol mecanico = rol(2L, "ROLE_MECHANIC");
        Usuario objetivo = usuario(5L, "mecanico", mecanico, true);

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(objetivo));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = usuarioService.eliminarLogico(5L, 9L);

        assertFalse(objetivo.getActive(), "la cuenta debe quedar inactiva");
        assertEquals(1, objetivo.getTokenVersion(), "la baja debe invalidar la sesión vigente");
        assertEquals(Boolean.FALSE, resultado.get("active"));
        assertEquals("mecanico", resultado.get("username"));
        verify(usuarioRepository).save(objetivo);
        verify(auditoriaService).registrar("DELETE", "USUARIO", 5L, "Baja lógica del usuario mecanico");
    }

    @Test
    @DisplayName("la baja es idempotente si el usuario ya estaba inactivo")
    void eliminarLogico_yaInactivo_okSinCambios() {
        Rol mecanico = rol(2L, "ROLE_MECHANIC");
        Usuario objetivo = usuario(5L, "mecanico", mecanico, false);

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(objetivo));

        Map<String, Object> resultado = usuarioService.eliminarLogico(5L, 9L);

        assertEquals(Boolean.FALSE, resultado.get("active"));
        assertEquals(0, objetivo.getTokenVersion(), "una baja repetida no debe tocar la versión del token");
        verify(usuarioRepository, never()).save(any(Usuario.class));
        verify(auditoriaService, never()).registrar(any(), any(), any(), any());
    }

    @Test
    @DisplayName("nadie puede darse de baja a sí mismo")
    void eliminarLogico_autobaja_400() {
        Usuario actual = usuario(9L, "admin", rol(1L, "ROLE_ADMIN"), true);
        when(usuarioRepository.findById(9L)).thenReturn(Optional.of(actual));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> usuarioService.eliminarLogico(9L, 9L));

        assertTrue(error.getMessage().contains("tu propia cuenta"));
        verify(usuarioRepository, never()).save(any(Usuario.class));
        verify(auditoriaService, never()).registrar(any(), any(), any(), any());
    }

    @Test
    @DisplayName("no se puede dar de baja al último administrador activo")
    void eliminarLogico_ultimoAdminActivo_400() {
        Rol admin = rol(1L, "ROLE_ADMIN");
        Usuario objetivo = usuario(5L, "admin-unico", admin, true);
        // Quien opera es administrador, pero su cuenta está inactiva: el único
        // administrador activo del sistema es el objetivo.
        Usuario actual = usuario(9L, "admin-inactivo", admin, false);

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(objetivo));
        when(usuarioRepository.findById(9L)).thenReturn(Optional.of(actual));
        when(usuarioRepository.findByRole_Name("ROLE_ADMIN")).thenReturn(List.of(objetivo, actual));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> usuarioService.eliminarLogico(5L, 9L));

        assertTrue(error.getMessage().contains("último administrador activo"));
        assertTrue(objetivo.getActive(), "el último administrador debe permanecer activo");
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("un no administrador no puede dar de baja a un administrador")
    void eliminarLogico_noAdminSobreAdmin_400() {
        Rol admin = rol(1L, "ROLE_ADMIN");
        Rol manager = rol(2L, "ROLE_MANAGER");
        Usuario objetivo = usuario(5L, "admin", admin, true);
        Usuario actual = usuario(9L, "manager", manager, true);

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(objetivo));
        when(usuarioRepository.findById(9L)).thenReturn(Optional.of(actual));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> usuarioService.eliminarLogico(5L, 9L));

        assertTrue(error.getMessage().contains("dar de baja a otro administrador"));
        assertTrue(objetivo.getActive());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("un administrador puede dar de baja a otro administrador si no es el último")
    void eliminarLogico_adminSobreAdmin_ok() {
        Rol admin = rol(1L, "ROLE_ADMIN");
        Usuario objetivo = usuario(5L, "admin-dos", admin, true);
        Usuario actual = usuario(9L, "admin-uno", admin, true);

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(objetivo));
        when(usuarioRepository.findById(9L)).thenReturn(Optional.of(actual));
        when(usuarioRepository.findByRole_Name("ROLE_ADMIN")).thenReturn(List.of(objetivo, actual));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = usuarioService.eliminarLogico(5L, 9L);

        assertEquals(Boolean.FALSE, resultado.get("active"));
        verify(usuarioRepository).save(objetivo);
        verify(auditoriaService).registrar("DELETE", "USUARIO", 5L, "Baja lógica del usuario admin-dos");
    }

    @Test
    @DisplayName("un usuario inexistente produce ResourceNotFoundException")
    void eliminarLogico_usuarioInexistente_404() {
        when(usuarioRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> usuarioService.eliminarLogico(404L, 9L));

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }
}
