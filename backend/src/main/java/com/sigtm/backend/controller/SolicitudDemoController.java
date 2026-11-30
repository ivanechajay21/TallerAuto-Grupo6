package com.sigtm.backend.controller;

import com.sigtm.backend.dto.CrearSolicitudDemoRequest;
import com.sigtm.backend.model.SolicitudDemo;
import com.sigtm.backend.service.SolicitudDemoService;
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
 * Recibe solicitudes comerciales de demostración desde el login público.
 *
 * <p>El endpoint es anónimo y solo registra el lead; no crea cuentas de usuario.
 * El equipo comercial puede consultar las solicitudes en la base de datos.</p>
 */
@RestController
@RequestMapping("/api/publico/solicitudes-demo")
@RequiredArgsConstructor
public class SolicitudDemoController {

    private final SolicitudDemoService service;

    @PostMapping
    public ResponseEntity<Map<String, Object>> crear(@Valid @RequestBody CrearSolicitudDemoRequest request) {
        SolicitudDemo solicitud = service.crear(request);
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("id", solicitud.getId());
        respuesta.put("message", "Solicitud recibida. El equipo comercial te contactará por WhatsApp.");
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }
}
