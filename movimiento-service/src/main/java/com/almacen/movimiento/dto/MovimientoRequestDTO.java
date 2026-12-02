package com.almacen.movimiento.dto;

import com.almacen.movimiento.model.TipoMovimiento;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record MovimientoRequestDTO(
        @NotNull @Positive Long productoId,
        @NotNull TipoMovimiento tipo,
        @NotNull @Positive Integer cantidad,
        @Size(max = 255) String observacion) {}
