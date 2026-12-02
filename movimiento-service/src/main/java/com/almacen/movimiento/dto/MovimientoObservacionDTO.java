package com.almacen.movimiento.dto;

import jakarta.validation.constraints.Size;

public record MovimientoObservacionDTO(@Size(max = 255) String observacion) {}
