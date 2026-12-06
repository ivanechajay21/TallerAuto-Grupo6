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
import com.sigtm.backend.security.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

/**
 * Gestiona el autoregistro de cuentas operativas y la verificación del correo.
 *
 * <p>El flujo es: el visitante elige uno de los roles permitidos, se crea la
 * cuenta <strong>inactiva</strong>, se emite un token de un solo uso (guardado
 * como hash) y se envía un enlace al correo. Los administradores y gerentes
 * reciben una notificación interna. La cuenta solo puede iniciar sesión después
 * de consumir el token.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RegistroService {

    /** Roles que un visitante puede solicitar desde el formulario público. */
    public static final Set<String> ROLES_PERMITIDOS = Set.of(
            "ROLE_MECHANIC", "ROLE_STOREKEEPER", "ROLE_RECEPTIONIST");

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final TokenVerificacionCuentaRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final NotificacionService notificacionService;
    private final RegistroNotificador registroNotificador;
    private final AuditoriaService auditoriaService;
    private final LoginAttemptService loginAttemptService;

    @Value("${app.registration.token-expiration-hours:24}")
    private long tokenExpirationHours;

    @Value("${app.registration.log-verification-link:false}")
    private boolean logVerificationLink;

    @Value("${app.reset-password.base-url:http://localhost:3000}")
    private String baseUrl;

    /**
     * Crea una cuenta inactiva y envía el enlace de verificación.
     *
     * @param solicitud datos validados del formulario público
     * @return correo registrado y si el enlace pudo enviarse
     * @throws IllegalArgumentException si el rol no está permitido o la contraseña incumple la política
     * @throws DuplicateResourceException si el usuario o el correo ya existen
     */
    @Transactional
    public RegistroResultado registrar(RegistroRequest solicitud) {
        return registrar(solicitud, null);
    }

    /**
     * Crea una cuenta inactiva y envía el enlace de verificación, registrando también
     * la IP de origen en el límite de autoregistros.
     *
     * @param solicitud datos validados del formulario público
     * @param ip        IP del cliente; puede ser {@code null}
     * @return correo registrado y si el enlace pudo enviarse
     * @throws IllegalArgumentException si el rol no está permitido o la contraseña incumple la política
     * @throws DuplicateResourceException si el usuario o el correo ya existen
     */
    @Transactional
    public RegistroResultado registrar(RegistroRequest solicitud, String ip) {
        String email = solicitud.email().trim().toLowerCase(Locale.ROOT);
        String username = solicitud.username().trim();

        loginAttemptService.recordRegistrationRequest(email, ip);
        PasswordPolicy.validate(solicitud.password(), username, email);

        if (!ROLES_PERMITIDOS.contains(solicitud.roleName())) {
            throw new IllegalArgumentException(
                    "Solo puedes registrarte como mecánico, almacenero o recepcionista.");
        }
        if (Boolean.TRUE.equals(usuarioRepository.existsByUsernameIgnoreCase(username))) {
            throw new DuplicateResourceException("El nombre de usuario ya está en uso");
        }
        if (usuarioRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new DuplicateResourceException("El correo ya está registrado");
        }

        Rol rol = rolRepository.findByName(solicitud.roleName())
                .orElseThrow(() -> new IllegalArgumentException(
                        "El rol seleccionado no está disponible. Contacta al administrador."));

        Usuario usuario = Usuario.builder()
                .name(solicitud.name().trim())
                .lastName(solicitud.lastName().trim())
                .username(username)
                .email(email)
                .phone(limpiar(solicitud.phone()))
                .password(passwordEncoder.encode(solicitud.password()))
                .role(rol)
                .active(false)
                .build();
        Usuario guardado = usuarioRepository.save(usuario);

        String token = generarToken();
        tokenRepository.save(TokenVerificacionCuenta.builder()
                .token(hashToken(token))
                .user(guardado)
                .expiryDate(LocalDateTime.now().plusHours(tokenExpirationHours))
                .used(false)
                .build());

        boolean enviado = enviarCorreoVerificacion(guardado, token);
        notificarNuevaCuentaTrasCommit(guardado, rol);
        auditoriaService.registrar("REGISTRO", "USUARIO", guardado.getId(),
                "Autoregistro de " + guardado.getUsername() + " con rol " + rol.getName()
                        + " (pendiente de verificación)");

        return new RegistroResultado(guardado.getEmail(), enviado);
    }

    /**
     * Consume el token de verificación y activa la cuenta.
     *
     * @param token token recibido en el enlace del correo
     * @throws IllegalArgumentException si el token no existe, expiró o ya fue usado
     */
    @Transactional
    public void verificar(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("El token de verificación es obligatorio.");
        }
        TokenVerificacionCuenta registro = tokenRepository.findByToken(hashToken(token))
                .orElseThrow(() -> new IllegalArgumentException(
                        "El enlace de verificación no es válido."));
        // Idempotente: si el enlace ya se consumió y la cuenta está activa (por
        // ejemplo, porque el cliente de correo abrió el enlace antes), no es un error.
        if (registro.isUsed()) {
            if (Boolean.TRUE.equals(registro.getUser().getActive())) {
                return;
            }
            throw new IllegalArgumentException(
                    "El enlace de verificación expiró o ya fue utilizado. Solicita uno nuevo al administrador.");
        }
        if (!registro.isValid()) {
            throw new IllegalArgumentException(
                    "El enlace de verificación expiró o ya fue utilizado. Solicita uno nuevo al administrador.");
        }

        Usuario usuario = registro.getUser();
        boolean estabaInactiva = !Boolean.TRUE.equals(usuario.getActive());
        if (estabaInactiva) {
            usuario.setActive(true);
            usuarioRepository.save(usuario);
            notificacionService.crear(usuario.getId(), "SISTEMA", "Cuenta verificada",
                    "Tu correo fue verificado. Ya puedes iniciar sesión en SIGTM.", "/acceso");
            auditoriaService.registrar("VERIFICACION_CUENTA", "USUARIO", usuario.getId(),
                    "Correo verificado para " + usuario.getUsername());
        }

        registro.setUsed(true);
        tokenRepository.save(registro);
    }

    private boolean enviarCorreoVerificacion(Usuario usuario, String token) {
        String nombre = (usuario.getName() + " "
                + (usuario.getLastName() == null ? "" : usuario.getLastName())).trim();
        boolean enviado = emailService.sendHtmlEmail(
                usuario.getEmail(),
                "Verifica tu cuenta — SIGTM",
                emailService.buildVerificationEmail(nombre, token));
        if (!enviado) {
            log.warn("No se pudo enviar el correo de verificación para el usuario {}",
                    usuario.getUsername());
            if (logVerificationLink) {
                log.info("Enlace de verificación (solo desarrollo) para {}: {}/verificar-cuenta?token={}",
                        usuario.getUsername(), baseUrl, token);
            }
        }
        return enviado;
    }

    /**
     * Encola la notificación para que se ejecute cuando la transacción termine.
     * El notificador abre una transacción nueva, por lo que un fallo al notificar
     * no revierte la cuenta recién creada.
     */
    private void notificarNuevaCuentaTrasCommit(Usuario usuario, Rol rol) {
        String username = usuario.getUsername();
        String roleDescription = rol.getDescription();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == TransactionSynchronization.STATUS_COMMITTED) {
                        registroNotificador.notificarNuevaCuenta(username, roleDescription);
                    }
                }
            });
        } else {
            registroNotificador.notificarNuevaCuenta(username, roleDescription);
        }
    }

    private String generarToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    /**
     * Resultado del autoregistro.
     *
     * @param email          correo normalizado de la cuenta creada
     * @param correoEnviado  {@code true} si el enlace de verificación salió por SMTP
     */
    public record RegistroResultado(String email, boolean correoEnviado) {
    }
}
