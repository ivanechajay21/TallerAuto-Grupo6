package com.sigtm.backend.security;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.sigtm.backend.exception.TooManyRequestsException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/**
 * Limita intentos de autenticación y recuperación por pareja usuario+IP, por usuario
 * y por IP.
 *
 * <p>El límite principal es la pareja <strong>usuario + IP</strong> (5 fallos): frena la
 * fuerza bruta contra una cuenta desde un origen concreto sin que un tercero pueda
 * bloquear la cuenta para todos los demás. Encima se aplican dos límites globales:
 * por usuario (100 fallos, para ataques distribuidos) y por IP (30 fallos, para
 * <em>password spraying</em> contra muchas cuentas). Cuando se alcanza un límite se
 * aplica un bloqueo progresivo: el primero dura 15 minutos y cada bloqueo consecutivo
 * duplica el anterior hasta un máximo de 4 horas. Un inicio de sesión correcto limpia
 * el estado del usuario y de la pareja usuario+IP; el estado global de la IP expira con
 * su ventana para no reiniciar los fallos acumulados contra otras cuentas.</p>
 *
 * <p>Para una instalación distribuida estos contadores deben sustituirse por Redis u
 * otra caché compartida; la caché local es suficiente para una única instancia.</p>
 */
@Service
public class LoginAttemptService {

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final int MAX_LOGIN_FAILURES_PER_USER = 100;
    private static final int MAX_LOGIN_FAILURES_PER_IP = 30;
    private static final int MAX_RESET_REQUESTS = 3;
    private static final int MAX_RESET_REQUESTS_PER_IP = 10;
    private static final int MAX_REGISTRATION_REQUESTS = 5;
    private static final int MAX_REGISTRATION_REQUESTS_PER_IP = 20;

    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final Duration STRIKE_WINDOW = Duration.ofHours(24);
    private static final Duration MAX_BLOCK = Duration.ofHours(4);
    private static final long MAX_CACHE_ENTRIES = 100_000L;

    private final Cache<String, Attempt> attempts = CacheBuilder.newBuilder()
            .expireAfterAccess(STRIKE_WINDOW)
            .maximumSize(MAX_CACHE_ENTRIES)
            .build();

    /**
     * Nivel de bloqueo acumulado por clave. Permite que los bloqueos repetidos de una
     * misma cuenta o IP sean cada vez más largos y expira por sí solo tras 24 horas.
     */
    private final Cache<String, Integer> strikes = CacheBuilder.newBuilder()
            .expireAfterWrite(STRIKE_WINDOW)
            .maximumSize(MAX_CACHE_ENTRIES)
            .build();

    private record Attempt(int count, Instant firstAttempt, Instant blockedUntil) {
    }

    // ------------------------------------------------------------------
    // Inicio de sesión
    // ------------------------------------------------------------------

    /**
     * Comprueba si el usuario puede intentar iniciar sesión.
     *
     * @param username nombre de usuario
     * @deprecated usar {@link #checkLoginAllowed(String, String)} para incluir la IP.
     */
    @Deprecated
    public void checkLoginAllowed(String username) {
        checkLoginAllowed(username, null);
    }

    /**
     * Comprueba los límites del usuario y de la IP de origen.
     *
     * @param username nombre de usuario
     * @param ip       IP del cliente; puede ser {@code null} si no se pudo determinar
     * @throws TooManyRequestsException si la cuenta o la IP están bloqueadas
     */
    public void checkLoginAllowed(String username, String ip) {
        check(loginPairKey(username, ip), MAX_LOGIN_FAILURES);
        check(loginUserKey(username), MAX_LOGIN_FAILURES_PER_USER);
        if (tieneIp(ip)) {
            check(loginIpKey(ip), MAX_LOGIN_FAILURES_PER_IP);
        }
    }

    /**
     * Registra un fallo de inicio de sesión para el usuario.
     *
     * @param username nombre de usuario
     * @return intentos restantes para el usuario antes del bloqueo
     * @deprecated usar {@link #recordLoginFailure(String, String)} para incluir la IP.
     */
    @Deprecated
    public int recordLoginFailure(String username) {
        return recordLoginFailure(username, null);
    }

    /**
     * Registra un fallo de inicio de sesión para el usuario y para la IP.
     *
     * @param username nombre de usuario
     * @param ip       IP del cliente; puede ser {@code null}
     * @return intentos restantes para el usuario antes del bloqueo
     */
    public int recordLoginFailure(String username, String ip) {
        int restantes = record(loginPairKey(username, ip), MAX_LOGIN_FAILURES);
        restantes = Math.min(restantes, record(loginUserKey(username), MAX_LOGIN_FAILURES_PER_USER));
        if (tieneIp(ip)) {
            restantes = Math.min(restantes, record(loginIpKey(ip), MAX_LOGIN_FAILURES_PER_IP));
        }
        return restantes;
    }

    /**
     * Limpia los fallos y el nivel de bloqueo de la pareja usuario+IP y del usuario.
     *
     * <p>No se limpia el contador global de la IP: un inicio de sesión válido no debe
     * reiniciar los fallos acumulados contra otras cuentas desde el mismo origen.</p>
     *
     * @param username nombre de usuario
     * @deprecated usar {@link #recordLoginSuccess(String, String)} para incluir la IP.
     */
    @Deprecated
    public void recordLoginSuccess(String username) {
        recordLoginSuccess(username, null);
    }

    /**
     * Limpia los fallos y el nivel de bloqueo de la pareja usuario+IP y del usuario.
     *
     * @param username nombre de usuario
     * @param ip       IP del cliente; puede ser {@code null}
     */
    public void recordLoginSuccess(String username, String ip) {
        // El parámetro ip se usa para limpiar el bloqueo de la pareja usuario+IP;
        // el contador global de la IP no se reinicia a propósito.
        attempts.invalidate(loginPairKey(username, ip));
        strikes.invalidate(loginPairKey(username, ip));
        attempts.invalidate(loginUserKey(username));
        strikes.invalidate(loginUserKey(username));
    }

    // ------------------------------------------------------------------
    // Recuperación de contraseña
    // ------------------------------------------------------------------

    public void recordResetRequest(String email) {
        recordResetRequest(email, null);
    }

    /**
     * Registra una solicitud de recuperación por correo y por IP.
     *
     * @param email correo solicitante
     * @param ip    IP del cliente; puede ser {@code null}
     */
    public void recordResetRequest(String email, String ip) {
        String emailKey = resetKey(email);
        check(emailKey, MAX_RESET_REQUESTS);
        if (tieneIp(ip)) {
            check(resetIpKey(ip), MAX_RESET_REQUESTS_PER_IP);
        }
        record(emailKey, MAX_RESET_REQUESTS);
        if (tieneIp(ip)) {
            record(resetIpKey(ip), MAX_RESET_REQUESTS_PER_IP);
        }
    }

    // ------------------------------------------------------------------
    // Autoregistro
    // ------------------------------------------------------------------

    public void recordRegistrationRequest(String email) {
        recordRegistrationRequest(email, null);
    }

    /**
     * Registra una solicitud de autoregistro por correo y por IP.
     *
     * @param email correo del registro
     * @param ip    IP del cliente; puede ser {@code null}
     */
    public void recordRegistrationRequest(String email, String ip) {
        String emailKey = registrationKey(email);
        check(emailKey, MAX_REGISTRATION_REQUESTS);
        if (tieneIp(ip)) {
            check(registrationIpKey(ip), MAX_REGISTRATION_REQUESTS_PER_IP);
        }
        record(emailKey, MAX_REGISTRATION_REQUESTS);
        if (tieneIp(ip)) {
            record(registrationIpKey(ip), MAX_REGISTRATION_REQUESTS_PER_IP);
        }
    }

    // ------------------------------------------------------------------
    // Núcleo del límite
    // ------------------------------------------------------------------

    private void check(String key, int limit) {
        Attempt attempt = attempts.getIfPresent(key);
        if (attempt == null) {
            return;
        }

        Instant now = Instant.now();
        if (attempt.blockedUntil() != null) {
            if (now.isBefore(attempt.blockedUntil())) {
                throw new TooManyRequestsException(mensajeEspera(attempt.blockedUntil(), now));
            }
            attempts.invalidate(key);
            return;
        }

        // Estado defensivo: el contador llegó al límite sin marca de bloqueo.
        if (attempt.count() >= limit) {
            int nivel = siguienteNivel(key);
            Instant blockedUntil = now.plus(duracionBloqueo(nivel));
            attempts.put(key, new Attempt(attempt.count(), attempt.firstAttempt(), blockedUntil));
            throw new TooManyRequestsException(mensajeEspera(blockedUntil, now));
        }
    }

    private int record(String key, int limit) {
        Instant now = Instant.now();
        Attempt current = attempts.getIfPresent(key);

        if (current != null && current.blockedUntil() != null) {
            if (now.isBefore(current.blockedUntil())) {
                return 0;
            }
            current = null;
        }

        if (current == null || now.isAfter(current.firstAttempt().plus(WINDOW))) {
            current = new Attempt(0, now, null);
        }

        int count = current.count() + 1;
        if (count >= limit) {
            int nivel = siguienteNivel(key);
            Instant blockedUntil = now.plus(duracionBloqueo(nivel));
            attempts.put(key, new Attempt(count, current.firstAttempt(), blockedUntil));
            return 0;
        }

        attempts.put(key, new Attempt(count, current.firstAttempt(), null));
        return limit - count;
    }

    private int siguienteNivel(String key) {
        Integer nivel = strikes.asMap().merge(key, 1, Integer::sum);
        return nivel == null ? 1 : nivel;
    }

    /**
     * Duración del bloqueo según el número de bloqueos consecutivos de la misma clave.
     * El primero dura 15 minutos y cada uno duplica al anterior hasta 4 horas.
     *
     * @param nivel número de bloqueo consecutivo, empezando en 1
     * @return duración del bloqueo
     */
    static Duration duracionBloqueo(int nivel) {
        int exponente = Math.min(Math.max(nivel - 1, 0), 10);
        long minutos = WINDOW.toMinutes() * (1L << exponente);
        return Duration.ofMinutes(Math.min(minutos, MAX_BLOCK.toMinutes()));
    }

    private String mensajeEspera(Instant blockedUntil, Instant now) {
        long segundos = Math.max(1, Duration.between(now, blockedUntil).toSeconds());
        long minutos = Math.max(1, (segundos + 59) / 60);
        String unidad = minutos == 1 ? "minuto" : "minutos";
        return "Demasiados intentos. Espera " + minutos + " " + unidad
                + " antes de volver a intentar.";
    }

    private boolean tieneIp(String ip) {
        return ip != null && !ip.isBlank();
    }

    private String loginPairKey(String username, String ip) {
        String usuario = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        String origen = ip == null ? "" : ip.trim().toLowerCase(Locale.ROOT);
        return normalize("login:par", usuario + "|" + origen);
    }

    private String loginUserKey(String username) {
        return normalize("login:user", username);
    }

    private String loginIpKey(String ip) {
        return normalize("login:ip", ip);
    }

    private String resetKey(String email) {
        return normalize("reset:email", email);
    }

    private String resetIpKey(String ip) {
        return normalize("reset:ip", ip);
    }

    private String registrationKey(String email) {
        return normalize("registro:email", email);
    }

    private String registrationIpKey(String ip) {
        return normalize("registro:ip", ip);
    }

    private String normalize(String type, String value) {
        return type + ':' + (value == null ? "" : value.trim().toLowerCase(Locale.ROOT));
    }
}
