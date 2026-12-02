package com.almacen.movimiento.client;

import com.almacen.movimiento.dto.ProductoDTO;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "producto-service")
public interface ProductoClient {
    @GetMapping("/api/productos/{id}/referencia")
    ProductoDTO obtener(@PathVariable("id") Long id);

    @GetMapping("/api/productos/catalogo")
    List<ProductoDTO> catalogoActivo();
}
