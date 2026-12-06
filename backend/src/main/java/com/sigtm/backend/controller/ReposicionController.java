package com.sigtm.backend.controller;

import com.sigtm.backend.dto.*;
import com.sigtm.backend.model.*;
import com.sigtm.backend.service.ReposicionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/reposicion")
@RequiredArgsConstructor
public class ReposicionController {
    private final ReposicionService service;

    @PostMapping("/solicitudes/{id}/convertir-orden")
    @PreAuthorize("hasAnyAuthority('COMPRAS:CREAR','ABASTECIMIENTO:CREAR')")
    public ResponseEntity<OrdenCompra> convertir(@PathVariable Long id, @RequestParam Long supplierId) {
        return ResponseEntity.ok(service.convertirEnOrden(id, supplierId));
    }

    @GetMapping("/solicitudes")
    @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<List<ComprasResponses.SolicitudCompraResponse>> listar() {
        return ResponseEntity.ok(service.listarDto());
    }

    @GetMapping("/solicitudes/{id}/historial")
    @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<?> historial(@PathVariable Long id) {
        return ResponseEntity.ok(service.historial(id));
    }

    @GetMapping("/sugerencias")
    @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<List<Map<String, Object>>> sugerencias() {
        return ResponseEntity.ok(service.sugerencias());
    }

    @PatchMapping("/solicitudes/{id}/estado")
    @PreAuthorize("hasAuthority('COMPRAS:APROBAR')")
    public ResponseEntity<ComprasResponses.SolicitudCompraResponse> estado(@PathVariable Long id,
            @Valid @RequestBody CambiarEstadoSolicitudRequest r) {
        return ResponseEntity.ok(service.cambiarEstadoDto(id, r.status().toUpperCase(), r.comment()));
    }

    @PostMapping("/solicitudes")
    @PreAuthorize("hasAnyAuthority('COMPRAS:CREAR','ABASTECIMIENTO:CREAR')")
    public ResponseEntity<ComprasResponses.SolicitudCompraResponse> crear(@Valid @RequestBody CrearSolicitudCompraRequest r) {
        return ResponseEntity.ok(service.crearDto(r));
    }

    /**
     * Actualiza las notas y líneas de una solicitud de compra pendiente.
     *
     * @param id identificador de la solicitud
     * @param r  nuevos datos de la solicitud
     * @return la solicitud actualizada
     */
    @PutMapping("/solicitudes/{id}")
    @PreAuthorize("hasAnyAuthority('COMPRAS:EDITAR','ABASTECIMIENTO:EDITAR')")
    public ResponseEntity<ComprasResponses.SolicitudCompraResponse> actualizar(@PathVariable Long id,
            @Valid @RequestBody CrearSolicitudCompraRequest r) {
        return ResponseEntity.ok(service.actualizarSolicitudDto(id, r));
    }
}
