package com.almacen.movimiento;

import static org.assertj.core.api.Assertions.assertThat;

import com.almacen.movimiento.model.Movimiento;
import com.almacen.movimiento.model.TipoMovimiento;
import com.almacen.movimiento.repository.MovimientoRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.time.LocalDateTime;

@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DataJpaTest(
        properties = {
            "spring.cloud.config.enabled=false",
            "eureka.client.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.datasource.url=jdbc:h2:mem:movimientos;MODE=MySQL;DB_CLOSE_DELAY=-1"
        })
class MovimientoRepositoryTests {
    @Autowired MovimientoRepository repository;

    @Test
    void aplicaFiltrosYExcluyeAnuladosDelSaldo() {
        var entrada = registrar(1L, TipoMovimiento.ENTRADA, 11, false);
        var salida = registrar(1L, TipoMovimiento.SALIDA, 4, false);
        var anulado = registrar(1L, TipoMovimiento.ENTRADA, 100, true);
        registrar(2L, TipoMovimiento.SALIDA, 3, true);

        assertThat(repository.filtrar(1L, null, LocalDateTime.now().minusHours(1), null, false))
                .extracting(Movimiento::getId)
                .containsExactly(salida.getId(), entrada.getId());
        assertThat(repository.filtrar(1L, TipoMovimiento.ENTRADA, null, LocalDateTime.now(), true))
                .extracting(Movimiento::getId)
                .containsExactly(anulado.getId(), entrada.getId());
        assertThat(repository.entradas(1L)).isEqualTo(11);
        assertThat(repository.salidas(1L)).isEqualTo(4);
        assertThat(repository.entradas(2L)).isZero();
        assertThat(repository.salidas(2L)).isZero();
        assertThat(repository.resumenStock())
                .singleElement()
                .satisfies(
                        resumen -> {
                            assertThat(resumen.getProductoId()).isEqualTo(1L);
                            assertThat(resumen.getEntradas()).isEqualTo(11);
                            assertThat(resumen.getSalidas()).isEqualTo(4);
                        });
    }

    private Movimiento registrar(
            long productoId, TipoMovimiento tipo, int cantidad, boolean anulado) {
        var movimiento = new Movimiento();
        movimiento.setProductoId(productoId);
        movimiento.setTipo(tipo);
        movimiento.setCantidad(cantidad);
        movimiento.setAnulado(anulado);
        return repository.saveAndFlush(movimiento);
    }
}
