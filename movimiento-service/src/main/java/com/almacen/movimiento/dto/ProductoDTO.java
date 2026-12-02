package com.almacen.movimiento.dto;

public record ProductoDTO(Long id, String codigo, String nombre, int stockMinimo, boolean activo) {}
