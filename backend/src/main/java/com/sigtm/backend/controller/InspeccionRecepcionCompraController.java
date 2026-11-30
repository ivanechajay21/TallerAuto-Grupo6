package com.sigtm.backend.controller;

import com.sigtm.backend.dto.ComprasResponses;
import com.sigtm.backend.model.InspeccionRecepcionCompra;
import com.sigtm.backend.service.InspeccionRecepcionCompraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * API de inspecciones de recepción de compra.
 *
 * <p>La edición y el borrado son control de calidad y no alteran el stock.</p>
 */
@RestController
@RequestMapping("/api/recepciones/{receiptId}/inspecciones")
@RequiredArgsConstructor
public class InspeccionRecepcionCompraController {
    private final InspeccionRecepcionCompraService service;

    @GetMapping
    @PreAuthorize("hasAuthority('COMPRAS:VER')")
    public ResponseEntity<List<ComprasResponses.InspeccionRecepcionCompraResponse>> listar(
            @PathVariable Long receiptId) {
        return ResponseEntity.ok(service.listarDto(receiptId));
    }

    @PostMapping("/producto/{productId}")
    @PreAuthorize("hasAuthority('COMPRAS:RECEPCIONAR')")
    public ResponseEntity<ComprasResponses.InspeccionRecepcionCompraResponse> registrar(
            @PathVariable Long receiptId, @PathVariable Long productId,
            @Valid @RequestBody InspeccionRecepcionCompra data) {
        return ResponseEntity.ok(service.registrarDto(receiptId, productId, data));
    }

    /**
     * Actualiza el resultado, las cantidades y las observaciones de una inspección.
     *
     * @return la inspección persistida
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('COMPRAS:RECEPCIONAR')")
    public ResponseEntity<ComprasResponses.InspeccionRecepcionCompraResponse> actualizar(
            @PathVariable Long receiptId, @PathVariable Long id,
            @Valid @RequestBody InspeccionRecepcionCompra data) {
        return ResponseEntity.ok(service.actualizarDto(receiptId, id, data));
    }

    /**
     * Elimina una inspección de la recepción.
     *
     * @return {@code 204 No Content}
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('COMPRAS:RECEPCIONAR')")
    public ResponseEntity<Void> eliminar(@PathVariable Long receiptId, @PathVariable Long id) {
        service.eliminar(receiptId, id);
        return ResponseEntity.noContent().build();
    }
}
