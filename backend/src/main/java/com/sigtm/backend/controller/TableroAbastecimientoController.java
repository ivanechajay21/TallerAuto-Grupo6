package com.sigtm.backend.controller;

import com.sigtm.backend.dto.TableroAbastecimientoResponse;
import com.sigtm.backend.service.TableroAbastecimientoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/abastecimiento/tablero")
@RequiredArgsConstructor
public class TableroAbastecimientoController {
    private final TableroAbastecimientoService service;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('COMPRAS:VER','ABASTECIMIENTO:VER')")
    public ResponseEntity<TableroAbastecimientoResponse> obtener() {
        return ResponseEntity.ok(service.obtener());
    }
}
