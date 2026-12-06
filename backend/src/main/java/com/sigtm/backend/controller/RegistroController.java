package com.sigtm.backend.controller;

import com.sigtm.backend.dto.RegistroRequest;
import com.sigtm.backend.dto.VerificarCuentaRequest;
import com.sigtm.backend.security.ClientIpResolver;
import com.sigtm.backend.service.RegistroService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Endpoints públicos de autoregistro y verificación de cuenta.
 *
 * <p>Comparten el prefijo {@code /api/autenticacion} y no requieren sesión. La
 * cuenta queda inactiva hasta que el visitante consume el enlace enviado a su
 * correo; mientras tanto, administradores y gerentes reciben una notificación
 * interna.</p>
 */
@RestController
@RequestMapping("/api/autenticacion")
@RequiredArgsConstructor
public class RegistroController {

    private final RegistroService registroService;

    /**
     * Registra una cuenta operativa (mecánico, almacenero o recepcionista).
     *
     * @param request datos del formulario público
     * @return mensaje, correo registrado e indicador de envío (201)
     */
    @PostMapping("/registro")
    public ResponseEntity<Map<String, Object>> registrar(@Valid @RequestBody RegistroRequest request,
                                                         HttpServletRequest httpRequest) {
        RegistroService.RegistroResultado resultado = registroService.registrar(
                request, ClientIpResolver.resolver(httpRequest));

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("message", resultado.correoEnviado()
                ? "Cuenta creada. Revisa tu correo y haz clic en el enlace de verificación antes de iniciar sesión."
                : "Cuenta creada, pero no se pudo enviar el correo de verificación. "
                        + "Pide a un administrador que active tu cuenta o revisa la configuración de correo.");
        respuesta.put("email", resultado.email());
        respuesta.put("correoEnviado", resultado.correoEnviado());
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    /**
     * Verifica el correo y activa la cuenta.
     *
     * @param request token del enlace recibido por correo
     * @return confirmación de la verificación (200)
     */
    @PostMapping("/verificar-cuenta")
    public ResponseEntity<Map<String, Object>> verificar(@Valid @RequestBody VerificarCuentaRequest request) {
        registroService.verificar(request.token());
        return ResponseEntity.ok(Map.of(
                "message", "Cuenta verificada correctamente. Ya puedes iniciar sesión."));
    }
}
