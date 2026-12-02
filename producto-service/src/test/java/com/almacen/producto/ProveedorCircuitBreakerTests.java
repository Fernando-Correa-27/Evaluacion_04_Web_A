package com.almacen.producto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.almacen.producto.client.ProveedorClient;
import com.almacen.producto.dto.ProductoRequestDTO;
import com.almacen.producto.dto.ProveedorDTO;
import com.almacen.producto.exception.ResourceNotFoundException;
import com.almacen.producto.exception.ServiceUnavailableException;
import com.almacen.producto.model.Producto;
import com.almacen.producto.model.UnidadMedida;
import com.almacen.producto.repository.ProductoRepository;
import com.almacen.producto.services.ProductoService;

import feign.FeignException;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Optional;

class ProveedorCircuitBreakerTests {
    private final ProductoRepository repository = mock(ProductoRepository.class);
    private final ProveedorClient client = mock(ProveedorClient.class);
    private final CircuitBreakerRegistry registry =
            CircuitBreakerRegistry.of(
                    CircuitBreakerConfig.custom()
                            .slidingWindowSize(2)
                            .minimumNumberOfCalls(2)
                            .waitDurationInOpenState(Duration.ofMillis(500))
                            .permittedNumberOfCallsInHalfOpenState(2)
                            .ignoreExceptions(FeignException.NotFound.class)
                            .build());
    private final ProductoService service = new ProductoService(repository, client, registry);

    @Test
    void degradaLecturasBloqueaEscriturasYSeRecupera() throws Exception {
        var breaker = registry.circuitBreaker("proveedorService");
        var transitions = new ArrayList<CircuitBreaker.StateTransition>();
        breaker.getEventPublisher()
                .onStateTransition(event -> transitions.add(event.getStateTransition()));
        var producto = new Producto();
        producto.setProveedorId(1L);
        producto.setNombre("Teclado");
        when(repository.findById(7L)).thenReturn(Optional.of(producto));
        when(client.obtener(1L)).thenThrow(mock(FeignException.ServiceUnavailable.class));

        assertThat(service.obtener(7L).proveedor().disponible()).isFalse();
        assertThat(service.obtener(7L).nombre()).isEqualTo("Teclado");
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThrows(ServiceUnavailableException.class, () -> service.crear(request()));
        verify(client, times(2)).obtener(1L);

        doReturn(new ProveedorDTO(1L, "DOC-1", "Proveedor", true)).when(client).obtener(1L);
        Thread.sleep(550);
        assertThat(service.obtener(7L).proveedor().disponible()).isTrue();
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.HALF_OPEN);
        assertThat(service.obtener(7L).proveedor().razonSocial()).isEqualTo("Proveedor");
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(transitions)
                .containsExactly(
                        CircuitBreaker.StateTransition.CLOSED_TO_OPEN,
                        CircuitBreaker.StateTransition.OPEN_TO_HALF_OPEN,
                        CircuitBreaker.StateTransition.HALF_OPEN_TO_CLOSED);
    }

    @Test
    void unProveedorInexistenteDevuelve404SinAbrirElCircuito() {
        var missing = mock(FeignException.NotFound.class);
        when(missing.status()).thenReturn(404);
        when(client.obtener(1L)).thenThrow(missing);
        assertThrows(ResourceNotFoundException.class, () -> service.crear(request()));
        assertThrows(ResourceNotFoundException.class, () -> service.crear(request()));
        var breaker = registry.circuitBreaker("proveedorService");
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isZero();
    }

    private ProductoRequestDTO request() {
        return new ProductoRequestDTO(
                "SKU", "Teclado", null, null, UnidadMedida.UNIDAD, BigDecimal.ONE, 3, 1L);
    }
}
