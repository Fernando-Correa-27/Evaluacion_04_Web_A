package com.almacen.producto.dto;

import com.almacen.producto.model.Producto;

public record ProductoCatalogoDTO(
        Long id, String codigo, String nombre, int stockMinimo, boolean activo) {
    public static ProductoCatalogoDTO de(Producto producto) {
        return new ProductoCatalogoDTO(
                producto.getId(),
                producto.getCodigo(),
                producto.getNombre(),
                producto.getStockMinimo(),
                producto.isActivo());
    }
}
