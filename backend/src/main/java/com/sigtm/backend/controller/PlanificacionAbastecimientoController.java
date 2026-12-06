package com.sigtm.backend.controller;

import com.sigtm.backend.dto.ActualizarPlanCompraRequest;
import com.sigtm.backend.dto.ComprasResponses;
import com.sigtm.backend.dto.CrearPlanCompraRequest;
import com.sigtm.backend.dto.RegistrarPronosticoDemandaRequest;
import com.sigtm.backend.model.*;
import com.sigtm.backend.service.PlanificacionAbastecimientoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** API de planificación; las solicitudes generadas aún requieren aprobación en el flujo normal. */
@RestController
@RequestMapping("/api/planificacion-abastecimiento")
@RequiredArgsConstructor
public class PlanificacionAbastecimientoController {
    private final PlanificacionAbastecimientoService service;

    @PutMapping("/pronosticos/productos/{productId}") @PreAuthorize("hasAnyAuthority('COMPRAS:EDITAR','ABASTECIMIENTO:EDITAR')")
    public ResponseEntity<ComprasResponses.PronosticoDemandaResponse> registrar(@PathVariable Long productId, @Valid @RequestBody RegistrarPronosticoDemandaRequest request) {
        return ResponseEntity.ok(service.registrarPronosticoDto(productId, request));
    }
    @GetMapping("/pronosticos") @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<List<ComprasResponses.PronosticoDemandaResponse>> pronosticos(@RequestParam String period) { return ResponseEntity.ok(service.listarPronosticosDto(period)); }
    @DeleteMapping("/pronosticos/{id}") @PreAuthorize("hasAnyAuthority('COMPRAS:EDITAR','ABASTECIMIENTO:ELIMINAR')")
    public ResponseEntity<Void> eliminarPronostico(@PathVariable Long id) {
        service.eliminarPronostico(id);
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/planes/generar") @PreAuthorize("hasAnyAuthority('COMPRAS:EDITAR','ABASTECIMIENTO:CREAR','ABASTECIMIENTO:EDITAR')")
    public ResponseEntity<ComprasResponses.PlanCompraResponse> generar(@RequestParam String period, @RequestParam(required = false) String notes) { return ResponseEntity.ok(service.generarDesdePronosticosDto(period, notes)); }
    @PostMapping("/planes") @PreAuthorize("hasAnyAuthority('COMPRAS:EDITAR','ABASTECIMIENTO:CREAR','ABASTECIMIENTO:EDITAR')")
    public ResponseEntity<ComprasResponses.PlanCompraResponse> crear(@Valid @RequestBody CrearPlanCompraRequest request) { return ResponseEntity.ok(service.crearPlanDto(request)); }
    @GetMapping("/planes") @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<List<ComprasResponses.PlanCompraResponse>> listar() { return ResponseEntity.ok(service.listarPlanesDto()); }
    @GetMapping("/planes/{id}") @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<ComprasResponses.PlanCompraResponse> obtener(@PathVariable Long id) { return ResponseEntity.ok(service.obtenerPlanDto(id)); }
    @PutMapping("/planes/{id}") @PreAuthorize("hasAnyAuthority('COMPRAS:EDITAR','ABASTECIMIENTO:EDITAR')")
    public ResponseEntity<ComprasResponses.PlanCompraResponse> actualizar(@PathVariable Long id,
            @Valid @RequestBody ActualizarPlanCompraRequest request) {
        return ResponseEntity.ok(service.actualizarPlanDto(id, request));
    }
    @DeleteMapping("/planes/{id}") @PreAuthorize("hasAnyAuthority('COMPRAS:EDITAR','ABASTECIMIENTO:ELIMINAR')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        service.eliminarPlan(id);
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/planes/{id}/convertir-solicitud") @PreAuthorize("hasAuthority('COMPRAS:APROBAR')")
    public ResponseEntity<ComprasResponses.SolicitudCompraResponse> convertir(@PathVariable Long id) { return ResponseEntity.ok(service.convertirEnSolicitudDto(id)); }
}
