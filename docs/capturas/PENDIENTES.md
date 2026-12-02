# Capturas manuales de Postman

Importa [la colección](../postman/Inventario-Almacen.postman_collection.json) y [el entorno](../postman/Inventario-Local.postman_environment.json). Elige `Inventario-Local`. En cada captura muestra el método, la URL resuelta con puerto 8080, el cuerpo de la solicitud cuando corresponda y el estado y cuerpo de la respuesta. Usa los valores encadenados de la colección y reemplaza los nombres entre llaves por los IDs que obtengas.

| Archivo sugerido | Método y URL | Cuerpo y respuesta que deben verse |
|---|---|---|
| `P01-proveedor-crear.png` | `POST http://localhost:8080/api/proveedores` | `{"documento":"PM-CAP-01","razonSocial":"Proveedor para captura"}` → 201, ID y activo. Usa un documento nuevo si existe. |
| `P02-proveedor-leer.png` | `GET http://localhost:8080/api/proveedores/{proveedorId}` | 200, documento y razón social. |
| `P03-proveedor-editar.png` | `PUT http://localhost:8080/api/proveedores/{proveedorId}` | `{"documento":"PM-CAP-01","razonSocial":"Proveedor actualizado"}` → 200. |
| `P04-producto-crear.png` | `POST http://localhost:8080/api/productos` | `{"codigo":"CAP-01","nombre":"Producto para captura","unidadMedida":"UNIDAD","precioUnitario":10,"stockMinimo":5,"proveedorId":{proveedorId}}` → 201. |
| `P05-feign-proveedor.png` | `GET http://localhost:8080/api/productos/{productoId}` | 200, `proveedor.disponible=true`, documento, razón social y activo. |
| `P06-producto-editar.png` | `PUT http://localhost:8080/api/productos/{productoId}` | Usa el cuerpo de P04 con `"nombre":"Producto actualizado"` → 200. |
| `P07-movimiento-crear.png` | `POST http://localhost:8080/api/movimientos` | `{"productoId":{productoId},"tipo":"ENTRADA","cantidad":10,"observacion":"Compra"}` → 201, ID y fecha del servidor. |
| `P08-movimiento-leer.png` | `GET http://localhost:8080/api/movimientos/{movimientoId}` | 200, tipo, cantidad, fecha y estado. |
| `P09-movimiento-editar.png` | `PUT http://localhost:8080/api/movimientos/{movimientoId}` | `{"observacion":"Factura confirmada"}` → 200, fecha y cantidad originales. |
| `P10-stock-feign.png` | `GET http://localhost:8080/api/movimientos/producto/{productoId}/stock` | 200, nombre, stock actual, stock mínimo y `bajoMinimo`. |
| `P11-error-stock.png` | `POST http://localhost:8080/api/movimientos` | `{"productoId":{productoId},"tipo":"SALIDA","cantidad":11}` → 422 por saldo insuficiente. |
| `P12-movimiento-anular.png` | `DELETE http://localhost:8080/api/movimientos/{movimientoId}` | 204. Usa la entrada P07, todavía sin salidas aceptadas. |
| `P13-movimiento-auditoria.png` | `GET http://localhost:8080/api/movimientos/producto/{productoId}?incluirAnulados=true` | 200 y `anulado=true`. |
| `P14-producto-baja.png` | `DELETE http://localhost:8080/api/productos/{productoId}` | 204. |
| `P15-proveedor-baja.png` | `DELETE http://localhost:8080/api/proveedores/{proveedorId}` | 204. |
| `P16-circuito-fallback.png` | `GET http://localhost:8080/api/productos/{cbProductoId}` | 200, datos locales y `proveedor.disponible=false`, con el mensaje del fallback. |
| `P17-circuito-escritura-503.png` | `POST http://localhost:8080/api/productos` | Usa el cuerpo de P04 con `"codigo":"CAP-CB-503"` y `proveedorId` de la demostración. Debe responder 503. |
| `P18-stock-fallback.png` | `GET http://localhost:8080/api/movimientos/producto/{cbProductoId}/stock` | 200, saldo 2, `nombreProducto="No disponible"` y `bajoMinimo=null`. |

Para P16 y P17, ejecuta `./scripts/demo-circuit-breaker.ps1 -EsperarCapturas` desde PowerShell 7 en la raíz. El script pausa con el circuito abierto y muestra los IDs. Para P18, ejecuta `./scripts/demo-circuit-breaker.ps1 -Dependencia producto-service -EsperarCapturas`. Presiona Entrar cuando termines cada sesión para reiniciar el servicio. Para usar las solicitudes de la colección durante la pausa, fija `cbMode` a `proveedor` o `producto` y completa `cbProductoId` y `cbProveedorId`. Al terminar, restaura `cbMode=normal`.
