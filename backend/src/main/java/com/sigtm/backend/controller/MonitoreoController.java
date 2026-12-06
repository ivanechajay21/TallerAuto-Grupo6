package com.sigtm.backend.controller;

import com.sigtm.backend.service.MonitoreoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Expone el resumen de monitoreo para la página de administración del frontend.
 *
 * <p>El endpoint requiere el permiso de auditoría; así los datos de JVM, base de datos
 * y errores HTTP no quedan disponibles para cualquier usuario autenticado.</p>
 */
@RestController
@RequestMapping("/api/monitoreo")
@RequiredArgsConstructor
public class MonitoreoController {

    private final MonitoreoService monitoreoService;

    @GetMapping("/resumen")
    @PreAuthorize("hasAuthority('MONITOREO:VER')")
    public ResponseEntity<Map<String, Object>> resumen() {
        return ResponseEntity.ok(monitoreoService.resumen());
    }
}
