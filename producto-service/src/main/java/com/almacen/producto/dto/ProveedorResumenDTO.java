package com.almacen.producto.dto;

public record ProveedorResumenDTO(
        boolean disponible, String documento, String razonSocial, Boolean activo, String mensaje) {
    public static ProveedorResumenDTO de(ProveedorDTO proveedor) {
        return new ProveedorResumenDTO(
                true, proveedor.documento(), proveedor.razonSocial(), proveedor.activo(), null);
    }
}
