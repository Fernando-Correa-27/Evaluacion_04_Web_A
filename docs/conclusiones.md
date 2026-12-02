# Conclusiones

1. El Gateway centraliza las operaciones de los tres dominios en un puerto. Eureka resuelve los nombres de los servicios y muestra el Gateway y los tres clientes de dominio registrados.
2. OpenFeign enriquece el catálogo de Producto con el proveedor y el stock de Movimiento con el nombre y mínimo del producto. La consulta general incorpora los activos con saldo cero mediante una sola llamada al catálogo.
3. La anulación lógica preserva el historial y modifica el saldo. La prueba con MySQL confirmó que, de ocho salidas de cuatro unidades frente a diez disponibles, se aceptaron dos y se rechazaron seis. El saldo quedó en dos.
4. Resilience4j mantuvo disponibles las lecturas basadas en datos locales durante las caídas. Las escrituras dependientes devolvieron 503. Actuator permitió observar la apertura, el estado de prueba y el cierre.

## Dificultad y solución

La prueba de humo detectó que el alta de un movimiento devolvía una fecha con fracciones de segundo y la lectura posterior devolvía la precisión de la columna DATETIME. Se reprodujo con POST y GET por el Gateway. La aplicación genera la fecha con precisión de segundos antes de persistirla. La prueba verifica que la fecha inicial se conserva incluso al editar la observación. [Bitácora](bitacora.md).
