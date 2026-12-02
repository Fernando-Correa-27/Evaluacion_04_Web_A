# Diagrama de microservicios

![Arquitectura de Inventario de almacén](diagrama-microservicios.png)

El Gateway y los tres servicios de dominio se registran en Eureka y cargan su configuración desde Config Server. Producto protege las lecturas de Proveedor con el circuito `proveedorService`. Movimiento protege las lecturas de Producto con `productoService`. Cada servicio de dominio es dueño de su esquema MySQL. La tabla `producto_saldo` coordina las escrituras de stock en Movimiento.

Usa `npm ci` y `npm run render:diagram` desde la raíz para regenerar el PNG a partir del [Mermaid](diagrama-microservicios.mmd).
