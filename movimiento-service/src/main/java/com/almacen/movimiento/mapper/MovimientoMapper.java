package com.almacen.movimiento.mapper;

import com.almacen.movimiento.dto.MovimientoRequestDTO;
import com.almacen.movimiento.dto.MovimientoResponseDTO;
import com.almacen.movimiento.model.Movimiento;

public final class MovimientoMapper {
    private MovimientoMapper() {}

    public static MovimientoResponseDTO aRespuesta(Movimiento movimiento) {
        return new MovimientoResponseDTO(
                movimiento.getId(),
                movimiento.getProductoId(),
                movimiento.getTipo(),
                movimiento.getCantidad(),
                movimiento.getFecha(),
                movimiento.getObservacion(),
                movimiento.isAnulado());
    }

    public static Movimiento aEntidad(MovimientoRequestDTO dto) {
        Movimiento movimiento = new Movimiento();
        movimiento.setProductoId(dto.productoId());
        movimiento.setTipo(dto.tipo());
        movimiento.setCantidad(dto.cantidad());
        movimiento.setObservacion(dto.observacion());
        return movimiento;
    }
}
