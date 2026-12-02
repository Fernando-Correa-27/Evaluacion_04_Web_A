package com.almacen.movimiento.services;

import com.almacen.movimiento.client.ProductoClient;
import com.almacen.movimiento.dto.*;
import com.almacen.movimiento.exception.*;
import com.almacen.movimiento.mapper.MovimientoMapper;
import com.almacen.movimiento.model.Movimiento;
import com.almacen.movimiento.model.TipoMovimiento;
import com.almacen.movimiento.repository.MovimientoRepository;
import com.almacen.movimiento.repository.ProductoSaldoRepository;

import feign.FeignException;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MovimientoService {
    private final MovimientoRepository repository;
    private final ProductoClient productoClient;
    private final ProductoSaldoRepository productoSaldoRepository;
    private final CircuitBreaker productoBreaker;

    public MovimientoService(
            MovimientoRepository repository,
            ProductoClient productoClient,
            ProductoSaldoRepository productoSaldoRepository,
            CircuitBreakerRegistry registry) {
        this.repository = repository;
        this.productoClient = productoClient;
        this.productoSaldoRepository = productoSaldoRepository;
        this.productoBreaker = registry.circuitBreaker("productoService");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoResponseDTO crear(MovimientoRequestDTO dto) {
        ProductoDTO producto = obtenerProducto(dto.productoId());
        if (!producto.activo()) {
            throw new UnprocessableException("El producto está inactivo");
        }
        bloquearSaldo(dto.productoId());
        if (dto.tipo() == TipoMovimiento.SALIDA) {
            long disponible = saldo(dto.productoId());
            if (dto.cantidad() > disponible) {
                throw new UnprocessableException("Stock insuficiente. Disponible: " + disponible);
            }
        }
        return MovimientoMapper.aRespuesta(repository.save(MovimientoMapper.aEntidad(dto)));
    }

    @Transactional(readOnly = true)
    public List<MovimientoResponseDTO> listar(
            Long productoId,
            TipoMovimiento tipo,
            LocalDateTime desde,
            LocalDateTime hasta,
            boolean incluirAnulados) {
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new IllegalArgumentException("hasta debe ser igual o posterior a desde");
        }
        return repository.filtrar(productoId, tipo, desde, hasta, incluirAnulados).stream()
                .map(MovimientoMapper::aRespuesta)
                .toList();
    }

    @Transactional(readOnly = true)
    public MovimientoResponseDTO obtener(Long id) {
        return MovimientoMapper.aRespuesta(buscar(id));
    }

    @Transactional
    public MovimientoResponseDTO actualizar(Long id, MovimientoObservacionDTO dto) {
        Movimiento movimiento = bloquearMovimiento(id);
        movimiento.setObservacion(dto.observacion());
        return MovimientoMapper.aRespuesta(movimiento);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void anular(Long id) {
        Long productoId =
                repository.buscarProductoId(id).orElseThrow(() -> movimientoInexistente(id));
        bloquearSaldo(productoId);
        Movimiento movimiento = bloquearMovimiento(id);
        if (movimiento.isAnulado()) {
            return;
        }
        if (movimiento.getTipo() == TipoMovimiento.ENTRADA
                && movimiento.getCantidad() > saldo(movimiento.getProductoId())) {
            throw new UnprocessableException("Anular la entrada dejaría el stock negativo");
        }
        movimiento.setAnulado(true);
    }

    @Transactional(readOnly = true)
    public List<MovimientoResponseDTO> historial(Long productoId, boolean incluirAnulados) {
        try {
            obtenerProducto(productoId);
        } catch (ServiceUnavailableException ignored) {
            // Durante la caída, los movimientos siguen estando disponibles en la base local.
        }
        return listar(productoId, null, null, null, incluirAnulados);
    }

    @Transactional(readOnly = true)
    public StockDTO stock(Long productoId) {
        ProductoDTO producto;
        try {
            producto = obtenerProducto(productoId);
        } catch (ServiceUnavailableException e) {
            producto = null;
        }
        return aStock(
                productoId,
                producto,
                repository.entradas(productoId),
                repository.salidas(productoId));
    }

    @Transactional(readOnly = true)
    public List<StockDTO> stockTodos() {
        List<ProductoDTO> productos;
        try {
            productos = productoBreaker.executeSupplier(productoClient::catalogoActivo);
        } catch (FeignException | CallNotPermittedException e) {
            return repository.resumenStock().stream()
                    .map(
                            resumen ->
                                    aStock(
                                            resumen.getProductoId(),
                                            null,
                                            resumen.getEntradas(),
                                            resumen.getSalidas()))
                    .toList();
        }
        Map<Long, MovimientoRepository.ResumenProducto> saldos =
                repository.resumenStock().stream()
                        .collect(
                                Collectors.toMap(
                                        MovimientoRepository.ResumenProducto::getProductoId,
                                        Function.identity()));
        return productos.stream()
                .map(
                        producto -> {
                            var resumen = saldos.get(producto.id());
                            long entradas = resumen == null ? 0 : resumen.getEntradas();
                            long salidas = resumen == null ? 0 : resumen.getSalidas();
                            return aStock(producto.id(), producto, entradas, salidas);
                        })
                .toList();
    }

    private StockDTO aStock(Long productoId, ProductoDTO producto, long entradas, long salidas) {
        long actual = entradas - salidas;
        if (producto == null) {
            return new StockDTO(productoId, "No disponible", entradas, salidas, actual, null, null);
        }
        return new StockDTO(
                productoId,
                producto.nombre(),
                entradas,
                salidas,
                actual,
                producto.stockMinimo(),
                actual < producto.stockMinimo());
    }

    private void bloquearSaldo(Long productoId) {
        productoSaldoRepository.asegurarFila(productoId);
        productoSaldoRepository
                .bloquear(productoId)
                .orElseThrow(
                        () ->
                                new IllegalStateException(
                                        "No se encontró la fila de control del producto"));
    }

    private Movimiento bloquearMovimiento(Long id) {
        return repository.bloquear(id).orElseThrow(() -> movimientoInexistente(id));
    }

    private ResourceNotFoundException movimientoInexistente(Long id) {
        return new ResourceNotFoundException("No existe el movimiento " + id);
    }

    private long saldo(Long productoId) {
        return repository.entradas(productoId) - repository.salidas(productoId);
    }

    private Movimiento buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> movimientoInexistente(id));
    }

    private ProductoDTO obtenerProducto(Long id) {
        try {
            return productoBreaker.executeSupplier(() -> productoClient.obtener(id));
        } catch (CallNotPermittedException e) {
            throw new ServiceUnavailableException(
                    "producto-service no disponible. No se puede validar el producto");
        } catch (FeignException e) {
            if (e.status() == 404) {
                throw new ResourceNotFoundException("No existe el producto " + id);
            }
            throw new ServiceUnavailableException(
                    "producto-service no disponible. No se puede validar el producto");
        }
    }
}
