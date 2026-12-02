package com.almacen.movimiento.repository;

import com.almacen.movimiento.model.ProductoSaldo;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ProductoSaldoRepository extends JpaRepository<ProductoSaldo, Long> {
    @Modifying
    @Query(
            value =
                    """
                    insert into producto_saldo (producto_id) values (:productoId)
                    on duplicate key update producto_id = :productoId
                    """,
            nativeQuery = true)
    void asegurarFila(Long productoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select saldo from ProductoSaldo saldo where saldo.productoId = :productoId")
    Optional<ProductoSaldo> bloquear(Long productoId);
}
