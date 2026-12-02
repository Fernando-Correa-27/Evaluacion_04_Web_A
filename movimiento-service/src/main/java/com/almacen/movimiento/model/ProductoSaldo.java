package com.almacen.movimiento.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "producto_saldo")
public class ProductoSaldo {
    @Id
    @Column(name = "producto_id")
    private Long productoId;

    protected ProductoSaldo() {}
}
