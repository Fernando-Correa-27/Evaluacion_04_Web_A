package com.almacen.producto.services;

import com.almacen.producto.client.ProveedorClient;
import com.almacen.producto.dto.*;
import com.almacen.producto.exception.*;
import com.almacen.producto.mapper.ProductoMapper;
import com.almacen.producto.model.Producto;
import com.almacen.producto.repository.ProductoRepository;

import feign.FeignException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProductoService {
    private final ProductoRepository repository;
    private final ProveedorClient proveedorClient;

    public ProductoService(ProductoRepository repository, ProveedorClient proveedorClient) {
        this.repository = repository;
        this.proveedorClient = proveedorClient;
    }

    @Transactional(readOnly = true)
    public List<ProductoResponseDTO> listar(boolean activo, Long proveedorId) {
        var items =
                proveedorId == null
                        ? repository.findByActivo(activo)
                        : repository.findByActivoAndProveedorId(activo, proveedorId);
        Map<Long, ProveedorResumenDTO> proveedores = new HashMap<>();
        return items.stream()
                .map(
                        producto ->
                                ProductoMapper.aRespuesta(
                                        producto,
                                        proveedores.computeIfAbsent(
                                                producto.getProveedorId(), this::resumenProveedor)))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductoResponseDTO obtener(Long id) {
        Producto producto = buscar(id);
        return ProductoMapper.aRespuesta(producto, resumenProveedor(producto.getProveedorId()));
    }

    @Transactional(readOnly = true)
    public List<ProductoCatalogoDTO> catalogoActivo() {
        return repository.findByActivo(true).stream().map(ProductoCatalogoDTO::de).toList();
    }

    @Transactional(readOnly = true)
    public ProductoCatalogoDTO referencia(Long id) {
        return ProductoCatalogoDTO.de(buscar(id));
    }

    @Transactional
    public ProductoResponseDTO crear(ProductoRequestDTO dto) {
        ProveedorDTO proveedor = validarProveedor(dto.proveedorId());
        if (repository.existsByCodigo(dto.codigo())) {
            throw new ConflictException("Ya existe un producto con ese código");
        }
        Producto producto = new Producto();
        ProductoMapper.aplicar(dto, producto);
        return ProductoMapper.aRespuesta(
                repository.save(producto), ProveedorResumenDTO.de(proveedor));
    }

    @Transactional
    public ProductoResponseDTO actualizar(Long id, ProductoRequestDTO dto) {
        Producto producto = buscar(id);
        ProveedorDTO proveedor = validarProveedor(dto.proveedorId());
        if (repository.existsByCodigoAndIdNot(dto.codigo(), id)) {
            throw new ConflictException("Ya existe un producto con ese código");
        }
        ProductoMapper.aplicar(dto, producto);
        return ProductoMapper.aRespuesta(
                repository.save(producto), ProveedorResumenDTO.de(proveedor));
    }

    @Transactional
    public void desactivar(Long id) {
        Producto producto = buscar(id);
        producto.setActivo(false);
        repository.save(producto);
    }

    private Producto buscar(Long id) {
        return repository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el producto " + id));
    }

    private ProveedorResumenDTO resumenProveedor(Long id) {
        return ProveedorResumenDTO.de(obtenerProveedor(id));
    }

    private ProveedorDTO validarProveedor(Long id) {
        ProveedorDTO proveedor = obtenerProveedor(id);
        if (!proveedor.activo()) {
            throw new UnprocessableException("El proveedor está inactivo");
        }
        return proveedor;
    }

    private ProveedorDTO obtenerProveedor(Long id) {
        try {
            return proveedorClient.obtener(id);
        } catch (FeignException e) {
            if (e.status() == 404) {
                throw new ResourceNotFoundException("No existe el proveedor " + id);
            }
            throw new ServiceUnavailableException("No fue posible consultar proveedor-service");
        }
    }
}
