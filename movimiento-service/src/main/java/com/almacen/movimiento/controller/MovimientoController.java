package com.almacen.movimiento.controller;

import com.almacen.movimiento.dto.MovimientoObservacionDTO;
import com.almacen.movimiento.dto.MovimientoRequestDTO;
import com.almacen.movimiento.dto.MovimientoResponseDTO;
import com.almacen.movimiento.dto.StockDTO;
import com.almacen.movimiento.model.TipoMovimiento;
import com.almacen.movimiento.services.MovimientoService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/movimientos")
public class MovimientoController {
    private final MovimientoService service;

    public MovimientoController(MovimientoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<MovimientoResponseDTO> crear(
            @Valid @RequestBody MovimientoRequestDTO dto) {
        var creado = service.crear(dto);
        return ResponseEntity.created(URI.create("/api/movimientos/" + creado.id())).body(creado);
    }

    @GetMapping
    public List<MovimientoResponseDTO> listar(
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) TipoMovimiento tipo,
            @RequestParam(required = false) LocalDateTime desde,
            @RequestParam(required = false) LocalDateTime hasta,
            @RequestParam(defaultValue = "false") boolean incluirAnulados) {
        return service.listar(productoId, tipo, desde, hasta, incluirAnulados);
    }

    @GetMapping("/{id}")
    public MovimientoResponseDTO obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PutMapping("/{id}")
    public MovimientoResponseDTO actualizar(
            @PathVariable Long id, @Valid @RequestBody MovimientoObservacionDTO dto) {
        return service.actualizar(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> anular(@PathVariable Long id) {
        service.anular(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/producto/{productoId}")
    public List<MovimientoResponseDTO> historial(
            @PathVariable Long productoId,
            @RequestParam(defaultValue = "false") boolean incluirAnulados) {
        return service.historial(productoId, incluirAnulados);
    }

    @GetMapping("/producto/{productoId}/stock")
    public StockDTO stock(@PathVariable Long productoId) {
        return service.stock(productoId);
    }

    @GetMapping("/stock")
    public List<StockDTO> stockTodos() {
        return service.stockTodos();
    }
}
