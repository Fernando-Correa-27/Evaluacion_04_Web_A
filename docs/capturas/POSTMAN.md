# Capturas de Postman de escritorio

El 1 de diciembre de 2026, Postman Runner ejecutó las solicitudes por el Gateway local en el puerto 8080. Pasaron **24 aserciones en 18 solicitudes** y no hubo errores de ejecución. Los IDs en las imágenes corresponden a registros de prueba.

| Ejecución | Solicitudes | Aserciones aprobadas | Captura |
|---|---:|---:|---|
| CRUD y Feign | 15 | 19 | [Resumen](postman/P00-postman-crud-resumen.jpg) |
| Caída de Proveedor | 2 | 3 | [Resumen](postman/P00-postman-caida-proveedor.jpg) |
| Caída de Producto | 1 | 2 | [Resumen](postman/P00-postman-caida-producto.jpg) |

## Solicitudes

| Caso | Método y URL | Resultado observado | Captura |
|---|---|---|---|
| P01 | `POST http://localhost:8080/api/proveedores` | 201, ID y proveedor activo | [Respuesta](postman/P01-proveedor-crear.jpg) · [Cuerpo enviado](postman/P01-proveedor-crear-cuerpo.jpg) |
| P02 | `GET http://localhost:8080/api/proveedores/{proveedorId}` | 200, documento y razón social | [Respuesta](postman/P02-proveedor-leer.jpg) |
| P03 | `PUT http://localhost:8080/api/proveedores/{proveedorId}` | 200, razón social actualizada | [Respuesta](postman/P03-proveedor-editar.jpg) · [Cuerpo enviado](postman/P03-proveedor-editar-cuerpo.jpg) |
| P04 | `POST http://localhost:8080/api/productos` | 201, producto y proveedor asociado | [Respuesta](postman/P04-producto-crear.jpg) · [Cuerpo enviado](postman/P04-producto-crear-cuerpo.jpg) |
| P05 | `GET http://localhost:8080/api/productos/{productoId}` | 200, bloque de proveedor enriquecido | [Respuesta](postman/P05-feign-proveedor.jpg) |
| P06 | `PUT http://localhost:8080/api/productos/{productoId}` | 200, nombre actualizado | [Respuesta](postman/P06-producto-editar.jpg) · [Cuerpo enviado](postman/P06-producto-editar-cuerpo.jpg) |
| P07 | `POST http://localhost:8080/api/movimientos` | 201, fecha asignada por el servidor | [Respuesta](postman/P07-movimiento-crear.jpg) · [Cuerpo enviado](postman/P07-movimiento-crear-cuerpo.jpg) |
| P08 | `GET http://localhost:8080/api/movimientos/{movimientoId}` | 200, tipo, cantidad, fecha y estado | [Respuesta](postman/P08-movimiento-leer.jpg) |
| P09 | `PUT http://localhost:8080/api/movimientos/{movimientoId}` | 200, observación editada y fecha original | [Respuesta](postman/P09-movimiento-editar.jpg) · [Cuerpo enviado](postman/P09-movimiento-editar-cuerpo.jpg) |
| P10 | `GET http://localhost:8080/api/movimientos/producto/{productoId}/stock` | 200, nombre, mínimo y saldo de 10 | [Respuesta](postman/P10-stock-feign.jpg) |
| P11 | `POST http://localhost:8080/api/movimientos` | 422, stock insuficiente | [Respuesta](postman/P11-error-stock.jpg) · [Cuerpo enviado](postman/P11-error-stock-cuerpo.jpg) |
| P12 | `DELETE http://localhost:8080/api/movimientos/{movimientoId}` | 204, anulación lógica | [Respuesta](postman/P12-movimiento-anular.jpg) |
| P13 | `GET http://localhost:8080/api/movimientos/producto/{productoId}?incluirAnulados=true` | 200, historial con `anulado=true` | [Respuesta](postman/P13-movimiento-auditoria.jpg) |
| P14 | `DELETE http://localhost:8080/api/productos/{productoId}` | 204, baja lógica de producto | [Respuesta](postman/P14-producto-baja.jpg) |
| P15 | `DELETE http://localhost:8080/api/proveedores/{proveedorId}` | 204, baja lógica de proveedor | [Respuesta](postman/P15-proveedor-baja.jpg) |
| P16 | `GET http://localhost:8080/api/productos/33` | 200, datos locales y `proveedor.disponible=false` | [Respuesta](postman/P16-circuito-fallback.jpg) |
| P17 | `POST http://localhost:8080/api/productos` | 503, escritura rechazada al no poder validar el proveedor | [Respuesta](postman/P17-circuito-escritura-503.jpg) · [Cuerpo enviado](postman/P17-circuito-escritura-503-cuerpo.jpg) |
| P18 | `GET http://localhost:8080/api/movimientos/producto/33/stock` | 200, saldo local de 2 y `bajoMinimo=null` | [Respuesta](postman/P18-stock-fallback.jpg) |

## Reproducción

Importa [la colección](../postman/Inventario-Almacen.postman_collection.json) y [el entorno](../postman/Inventario-Local.postman_environment.json). La suite normal usa `cbMode=normal`. Para repetir los escenarios de caída, usa `./scripts/demo-circuit-breaker.ps1 -EsperarCapturas`. Para la caída de Producto añade `-Dependencia producto-service`. Durante la pausa, usa los IDs mostrados por el script para ejecutar las solicitudes de fallback en Postman.

[Registro local de apertura y recuperación de ambos servicios](../evidencias/postman-escritorio-caidas.txt). [Revalidación de la colección completa con Newman](../evidencias/newman-resultado.txt).
