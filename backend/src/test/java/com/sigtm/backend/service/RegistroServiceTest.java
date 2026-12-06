package com.sigtm.backend.service;

import com.sigtm.backend.dto.RegistroRequest;
import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.model.Rol;
import com.sigtm.backend.model.TokenVerificacionCuenta;
import com.sigtm.backend.model.Usuario;
import com.sigtm.backend.repository.RolRepository;
import com.sigtm.backend.repository.TokenVerificacionCuentaRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.security.LoginAttemptService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Pruebas del autoregistro público y de la verificación de cuentas. */
@ExtendWith(MockitoExtension.class)
class RegistroServiceTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private RolRepository rolRepository;
    @Mock private TokenVerificacionCuentaRepository tokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailService emailService;
    @Mock private NotificacionService notificacionService;
    @Mock private RegistroNotificador registroNotificador;
    @Mock private AuditoriaService auditoriaService;
    @Mock private LoginAttemptService loginAttemptService;

    @InjectMocks private RegistroService service;

    private final Rol rolMecanico = Rol.builder().name("ROLE_MECHANIC").description("Mecánico").build();

    @BeforeEach
    void configurar() {
        ReflectionTestUtils.setField(service, "tokenExpirationHours", 24L);
        ReflectionTestUtils.setField(service, "logVerificationLink", false);
        ReflectionTestUtils.setField(service, "baseUrl", "http://localhost:3000");
    }

    @Test
    @DisplayName("un registro válido crea la cuenta inactiva, envía el correo y notifica a admin y gerente")
    void registraCuentaValida() {
        when(usuarioRepository.existsByUsernameIgnoreCase("juan")).thenReturn(false);
        when(usuarioRepository.findByEmailIgnoreCase("juan@example.com")).thenReturn(Optional.empty());
        when(rolRepository.findByName("ROLE_MECHANIC")).thenReturn(Optional.of(rolMecanico));
        when(passwordEncoder.encode("ClaveSegura1!")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            usuario.setId(7L);
            return usuario;
        });
        when(emailService.sendHtmlEmail(anyString(), anyString(), any())).thenReturn(true);

        RegistroService.RegistroResultado resultado =
                service.registrar(solicitud("ClaveSegura1!", "ROLE_MECHANIC"));

        ArgumentCaptor<Usuario> usuarioCaptor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(usuarioCaptor.capture());
        Usuario creado = usuarioCaptor.getValue();
        assertFalse(creado.getActive(), "La cuenta debe nacer inactiva hasta verificar el correo");
        assertEquals("hash-bcrypt", creado.getPassword());
        assertEquals("juan@example.com", creado.getEmail());
        assertEquals("ROLE_MECHANIC", creado.getRole().getName());

        ArgumentCaptor<TokenVerificacionCuenta> tokenCaptor =
                ArgumentCaptor.forClass(TokenVerificacionCuenta.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        assertEquals(64, tokenCaptor.getValue().getToken().length(),
                "El token debe guardarse como hash SHA-256, no en claro");

        verify(emailService).sendHtmlEmail(eq("juan@example.com"), eq("Verifica tu cuenta — SIGTM"), any());
        verify(registroNotificador).notificarNuevaCuenta("juan", "Mecánico");
        verify(auditoriaService).registrar(eq("REGISTRO"), eq("USUARIO"), eq(7L), contains("juan"));
        assertTrue(resultado.correoEnviado());
    }

    @Test
    @DisplayName("un rol no permitido se rechaza antes de tocar la base de datos")
    void rechazaRolNoPermitido() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.registrar(solicitud("ClaveSegura1!", "ROLE_ADMIN")));

        assertTrue(error.getMessage().contains("mecánico"));
        verifyNoInteractions(rolRepository);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("una contraseña que no cumple la política se rechaza")
    void rechazaPasswordDebil() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.registrar(solicitud("corta", "ROLE_MECHANIC")));

        assertTrue(error.getMessage().contains("12 caracteres"));
        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(rolRepository);
    }

    @Test
    @DisplayName("un correo ya registrado devuelve conflicto")
    void rechazaCorreoDuplicado() {
        when(usuarioRepository.existsByUsernameIgnoreCase("juan")).thenReturn(false);
        when(usuarioRepository.findByEmailIgnoreCase("juan@example.com"))
                .thenReturn(Optional.of(new Usuario()));

        assertThrows(DuplicateResourceException.class,
                () -> service.registrar(solicitud("ClaveSegura1!", "ROLE_MECHANIC")));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("un token vigente confirma el correo y deja la cuenta pendiente de aprobación")
    void verificaTokenVigente() {
        Usuario usuario = Usuario.builder().id(5L).username("juan").active(false).build();
        TokenVerificacionCuenta token = TokenVerificacionCuenta.builder()
                .token("hash")
                .user(usuario)
                .expiryDate(LocalDateTime.now().plusHours(1))
                .used(false)
                .build();
        when(tokenRepository.findByToken(anyString())).thenReturn(Optional.of(token));

        service.verificar("token-en-claro");

        assertFalse(usuario.getActive());
        assertTrue(token.isUsed());
        verify(usuarioRepository, never()).save(any());
        verify(tokenRepository).save(token);
        verify(notificacionService).crear(eq(5L), eq("SISTEMA"), eq("Correo verificado"),
                contains("pendiente de aprobación"), eq("/acceso"));
        verify(auditoriaService).registrar(eq("VERIFICACION_CUENTA"), eq("USUARIO"), eq(5L),
                contains("juan"));
    }

    @Test
    @DisplayName("un enlace ya usado con la cuenta activa no falla de nuevo")
    void verificacionIdempotente() {
        Usuario usuario = Usuario.builder().id(5L).username("juan").active(true).build();
        TokenVerificacionCuenta token = TokenVerificacionCuenta.builder()
                .token("hash")
                .user(usuario)
                .expiryDate(LocalDateTime.now().minusHours(1))
                .used(true)
                .build();
        when(tokenRepository.findByToken(anyString())).thenReturn(Optional.of(token));

        service.verificar("token-ya-usado");

        assertTrue(usuario.getActive());
        verify(usuarioRepository, never()).save(any());
        verify(tokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("un token expirado no activa la cuenta")
    void rechazaTokenExpirado() {        Usuario usuario = Usuario.builder().id(5L).username("juan").active(false).build();
        TokenVerificacionCuenta token = TokenVerificacionCuenta.builder()
                .token("hash")
                .user(usuario)
                .expiryDate(LocalDateTime.now().minusMinutes(1))
                .used(false)
                .build();
        when(tokenRepository.findByToken(anyString())).thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> service.verificar("token-expirado"));
        assertFalse(usuario.getActive());
        verify(usuarioRepository, never()).save(any());
    }

    private RegistroRequest solicitud(String password, String roleName) {
        return new RegistroRequest(
                "Juan", "Pérez", "juan", "Juan@Example.com", "999888777", password, roleName);
    }
}
