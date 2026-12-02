# Sustentación individual

## Demostración

1. Abre Eureka en el puerto 8761 y reconoce los cuatro clientes UP.
2. En Postman, ejecuta CRUD por el puerto 8080. Registra una entrada, edita su observación y consulta el stock. Anula el movimiento y muestra el historial con `incluirAnulados=true`.
3. Consulta Producto y señala el documento, razón social y estado del proveedor. En stock, señala el nombre y mínimo que aporta Producto.
4. Ejecuta `./scripts/demo-circuit-breaker.ps1 -EsperarCapturas`. Muestra la respuesta normal, la degradación 200, el rechazo 503 y las transiciones de recuperación.
5. Ejecuta `./scripts/test-concurrencia.ps1`. Compara los resultados 201 y 422 con el saldo final.

## Preguntas y respuestas

| Pregunta | Respuesta |
|---|---|
| ¿Qué servicio controla cada dato? | Proveedor y Producto administran sus catálogos. Movimiento conserva el Kardex. Cada uno posee un esquema y usa IDs para las referencias externas. |
| ¿Qué hace Eureka y qué hace Gateway? | Eureka registra las instancias. Gateway resuelve una ruta `lb://servicio` mediante el balanceador y reenvía la solicitud. |
| ¿Cómo se configura OpenFeign? | Una interfaz `@FeignClient` usa el nombre de Eureka y anotaciones Spring MVC. Config Server suministra los tiempos de conexión y lectura. |
| ¿Cómo se verifica Feign? | El GET de Producto incorpora documento, razón social y activo de Proveedor. El stock incluye nombre y mínimo de Producto. |
| ¿Cómo se obtiene el stock general? | Movimiento pide en una llamada el catálogo activo y lo cruza con los totales agrupados. Los activos sin historial tienen saldo cero. |
| ¿Qué significan CLOSED, OPEN y HALF_OPEN? | CLOSED admite llamadas y registra resultados. OPEN las rechaza temporalmente. HALF_OPEN admite llamadas de prueba y vuelve a cerrar o abrir según el resultado. |
| ¿Por qué una lectura puede responder 200 y una escritura 503? | La lectura conserva los datos locales y marca los remotos como desconocidos. La escritura requiere comprobar la existencia y el estado de la referencia. |
| ¿Qué sucede si el remoto devuelve 404? | El 404 es un resultado funcional de una referencia inexistente. Se conserva en escrituras y se excluye de los fallos del circuito. |
| ¿Cómo se impide un saldo negativo con peticiones simultáneas? | Una fila por producto se bloquea dentro de la transacción. El siguiente escritor espera y consulta el saldo confirmado antes de validar. |
| ¿Qué hacen PUT y DELETE de Movimiento? | PUT cambia la observación. DELETE marca `anulado` y lo excluye del stock. Si anular una entrada deja saldo negativo, devuelve 422. |
| ¿Qué ocurre al desactivar un proveedor asociado? | La baja conserva sus productos para evitar una dependencia circular. Las siguientes escrituras que lo validen devuelven 422. |
| ¿Y si Config Server está apagado durante el arranque? | Los cuatro clientes reintentan la importación obligatoria y cierran si sigue inaccesible. |

## Qué debo poder explicar

- Seguir una petición desde React o Postman hasta Gateway, Eureka, el servicio y su esquema.
- Localizar el DTO de edición, la consulta JPQL y el bloqueo de `producto_saldo`.
- Diferenciar un 422 de inventario de un 503 de dependencia.
- Mostrar el fallback y explicar las transiciones de recuperación.
- Configurar URLs, perfiles y credenciales mediante variables de entorno.
