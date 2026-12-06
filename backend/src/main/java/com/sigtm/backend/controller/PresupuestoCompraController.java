package com.sigtm.backend.controller;

import com.sigtm.backend.dto.EstadoPresupuestoCompraResponse;
import com.sigtm.backend.model.PresupuestoCompra;
import com.sigtm.backend.service.PresupuestoCompraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * API de presupuestos mensuales de compra.
 *
 * <p>El guardado es un upsert por período; la baja es lógica para conservar el
 * histórico y permitir reactivar el mismo período.</p>
 */
@RestController
@RequestMapping("/api/presupuestos-compras")
@RequiredArgsConstructor
public class PresupuestoCompraController {

    private final PresupuestoCompraService service;

    @PostMapping
    @PreAuthorize("hasAuthority('COMPRAS:APROBAR')")
    public ResponseEntity<PresupuestoCompra> guardar(@Valid @RequestBody PresupuestoCompra presupuesto) {
        return ResponseEntity.ok(service.guardar(presupuesto));
    }

    @GetMapping("/{periodo}")
    @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<EstadoPresupuestoCompraResponse> estado(@PathVariable String periodo) {
        return ResponseEntity.ok(service.estado(periodo));
    }

    /**
     * Desactiva el presupuesto de un período sin eliminar sus datos.
     *
     * @param periodo período en formato {@code AAAA-MM}
     * @return {@code 204 No Content}
     */
    @DeleteMapping("/{periodo}")
    @PreAuthorize("hasAnyAuthority('COMPRAS:APROBAR','ABASTECIMIENTO:ELIMINAR')")
    public ResponseEntity<Void> desactivar(@PathVariable String periodo) {
        service.desactivar(periodo);
        return ResponseEntity.noContent().build();
    }
}
