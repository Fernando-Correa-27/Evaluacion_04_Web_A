package com.almacen.movimiento;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.almacen.movimiento.client.ProductoClient;
import com.almacen.movimiento.dto.*;
import com.almacen.movimiento.exception.ResourceNotFoundException;
import com.almacen.movimiento.exception.ServiceUnavailableException;
import com.almacen.movimiento.exception.UnprocessableException;
import com.almacen.movimiento.model.Movimiento;
import com.almacen.movimiento.model.ProductoSaldo;
import com.almacen.movimiento.model.TipoMovimiento;
import com.almacen.movimiento.repository.MovimientoRepository;
import com.almacen.movimiento.repository.ProductoSaldoRepository;
import com.almacen.movimiento.services.MovimientoService;

import feign.FeignException;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class MovimientoServiceTests {
    @Mock MovimientoRepository repository;
    @Mock ProductoClient productoClient;
    @Mock ProductoSaldoRepository productoSaldoRepository;
    @Spy CircuitBreakerRegistry registry = CircuitBreakerRegistry.ofDefaults();
    @InjectMocks MovimientoService service;

    @Test
    void registraEntrada() {
        when(productoSaldoRepository.bloquear(1L))
                .thenReturn(Optional.of(mock(ProductoSaldo.class)));
        when(productoClient.obtener(1L)).thenReturn(new ProductoDTO(1L, "SKU", "Arroz", 5, true));
        when(repository.save(any()))
                .thenAnswer(
                        i -> {
                            var m = (com.almacen.movimiento.model.Movimiento) i.getArgument(0);
                            m.setId(4L);
                            return m;
                        });
        var saved =
                service.crear(new MovimientoRequestDTO(1L, TipoMovimiento.ENTRADA, 10, "Compra"));
        assertEquals(4L, saved.id());
        assertEquals(10, saved.cantidad());
    }

    @Test
    void rechazaSalidaMayorQueStock() {
        when(productoSaldoRepository.bloquear(1L))
                .thenReturn(Optional.of(mock(ProductoSaldo.class)));
        when(productoClient.obtener(1L)).thenReturn(new ProductoDTO(1L, "SKU", "Arroz", 5, true));
        when(repository.entradas(1L)).thenReturn(3L);
        when(repository.salidas(1L)).thenReturn(1L);
        assertThrows(
                UnprocessableException.class,
                () -> service.crear(new MovimientoRequestDTO(1L, TipoMovimiento.SALIDA, 5, null)));
        verify(repository, never()).save(any());
    }

    @Test
    void calculaStockActual() {
        when(productoClient.obtener(1L)).thenReturn(new ProductoDTO(1L, "SKU", "Arroz", 5, true));
        when(repository.entradas(1L)).thenReturn(12L);
        when(repository.salidas(1L)).thenReturn(4L);
        var stock = service.stock(1L);
        assertEquals(8, stock.stockActual());
        assertFalse(stock.bajoMinimo());
    }

    @Test
    void anularEntradaSeRechazaSiDejariaSaldoNegativo() {
        var movimiento = mockAnulacion(TipoMovimiento.ENTRADA);
        when(repository.entradas(1L)).thenReturn(6L);
        when(repository.salidas(1L)).thenReturn(5L);
        assertThrows(UnprocessableException.class, () -> service.anular(3L));
        assertFalse(movimiento.isAnulado());
    }

    @Test
    void anularSalidaEsIdempotente() {
        var movimiento = mockAnulacion(TipoMovimiento.SALIDA);
        service.anular(3L);
        service.anular(3L);
        assertTrue(movimiento.isAnulado());
        verify(repository, never()).entradas(any());
    }

    @Test
    void rechazaProductoInactivoSinAccederAlSaldo() {
        when(productoClient.obtener(1L)).thenReturn(new ProductoDTO(1L, "SKU", "Arroz", 5, false));
        assertThrows(
                UnprocessableException.class,
                () -> service.crear(new MovimientoRequestDTO(1L, TipoMovimiento.ENTRADA, 1, null)));
        verifyNoInteractions(productoSaldoRepository, repository);
    }

    @Test
    void devuelveStockLocalYNiegaEscriturasCuandoProductoNoResponde() {
        when(productoClient.obtener(1L)).thenThrow(mock(FeignException.ServiceUnavailable.class));
        when(repository.entradas(1L)).thenReturn(6L);
        when(repository.salidas(1L)).thenReturn(2L);
        var stock = service.stock(1L);
        assertEquals(4, stock.stockActual());
        assertEquals("No disponible", stock.nombreProducto());
        assertNull(stock.bajoMinimo());
        assertNull(stock.stockMinimo());
        assertThrows(
                ServiceUnavailableException.class,
                () -> service.crear(new MovimientoRequestDTO(1L, TipoMovimiento.ENTRADA, 1, null)));
        verifyNoInteractions(productoSaldoRepository);
        verify(repository, never()).save(any());
    }

    @Test
    void productoInexistenteConserva404() {
        var missing = mock(FeignException.NotFound.class);
        when(missing.status()).thenReturn(404);
        when(productoClient.obtener(1L)).thenThrow(missing);
        assertThrows(ResourceNotFoundException.class, () -> service.stock(1L));
        verifyNoInteractions(repository);
    }

    @Test
    void stockGeneralIncluyeProductosSinHistorialDesdeUnaLlamadaAlCatalogo() {
        when(productoClient.catalogoActivo())
                .thenReturn(List.of(new ProductoDTO(1L, "SKU", "Arroz", 5, true)));
        when(repository.resumenStock()).thenReturn(List.of());
        var stock = service.stockTodos().getFirst();
        assertEquals(0, stock.stockActual());
        assertTrue(stock.bajoMinimo());
        verify(productoClient).catalogoActivo();
        verifyNoMoreInteractions(productoClient);
    }

    private Movimiento mockAnulacion(TipoMovimiento tipo) {
        var movimiento = new Movimiento();
        movimiento.setProductoId(1L);
        movimiento.setTipo(tipo);
        movimiento.setCantidad(6);
        when(repository.buscarProductoId(3L)).thenReturn(Optional.of(1L));
        when(repository.bloquear(3L)).thenReturn(Optional.of(movimiento));
        when(productoSaldoRepository.bloquear(1L))
                .thenReturn(Optional.of(mock(ProductoSaldo.class)));
        return movimiento;
    }
}
