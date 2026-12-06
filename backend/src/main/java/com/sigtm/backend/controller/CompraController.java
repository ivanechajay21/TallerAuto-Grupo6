package com.sigtm.backend.controller;

import com.sigtm.backend.dto.CrearOrdenCompraRequest;
import com.sigtm.backend.dto.RecepcionarCompraRequest;
import com.sigtm.backend.dto.DevolverCompraRequest;
import com.sigtm.backend.model.OrdenCompra;
import com.sigtm.backend.model.RecepcionCompra;
import com.sigtm.backend.service.CompraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** API REST para órdenes de compra y recepción de mercadería. */
@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {
    private final CompraService compraService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<List<OrdenCompra>> listar() {
        return ResponseEntity.ok(compraService.listar());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<OrdenCompra> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(compraService.obtener(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('COMPRAS:CREAR')")
    public ResponseEntity<OrdenCompra> crear(@Valid @RequestBody CrearOrdenCompraRequest request) {
        return ResponseEntity.ok(compraService.crear(request));
    }

    /**
     * Actualiza una orden de compra pendiente de aprobación o una cotización vigente.
     *
     * @param id      identificador del documento
     * @param request nuevos datos de proveedor, fechas, notas y líneas
     * @return el documento actualizado con sus líneas y total recalculado
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('COMPRAS:EDITAR')")
    public ResponseEntity<OrdenCompra> actualizar(@PathVariable Long id,
                                                  @Valid @RequestBody CrearOrdenCompraRequest request) {
        return ResponseEntity.ok(compraService.actualizarOrden(id, request));
    }

    @PostMapping("/{id}/devoluciones") @PreAuthorize("hasAuthority('COMPRAS:DEVOLVER')")
    public ResponseEntity<OrdenCompra> devolver(@PathVariable Long id, @Valid @RequestBody DevolverCompraRequest request) { return ResponseEntity.ok(compraService.devolver(id, request)); }

    @PostMapping("/{id}/recepciones")
    @PreAuthorize("hasAuthority('COMPRAS:RECEPCIONAR')")
    public ResponseEntity<RecepcionCompra> recepcionar(@PathVariable Long id,
                                                        @Valid @RequestBody RecepcionarCompraRequest request) {
        return ResponseEntity.ok(compraService.recepcionar(id, request));
    }

    @GetMapping("/{id}/recepciones")
    @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<List<RecepcionCompra>> listarRecepciones(@PathVariable Long id) {
        return ResponseEntity.ok(compraService.listarRecepciones(id));
    }

    @PatchMapping("/{id}/anular")
    @PreAuthorize("hasAuthority('COMPRAS:ANULAR')")
    public ResponseEntity<OrdenCompra> anular(@PathVariable Long id) {
        return ResponseEntity.ok(compraService.anular(id));
    }
}
