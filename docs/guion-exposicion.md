# Guion de exposición del inventario de almacén

**Fernando Luis Correa Huincho · Sección A · Evaluación N.º 04**

Duración aproximada de 6 a 7 minutos, incluida la demostración.

## 1. Apertura · 40 segundos

**En pantalla.** Abre el [panel de inventario](http://localhost:5173).

> Buenos días, profesor. Soy Fernando Luis Correa Huincho, de la sección A. Presento un inventario que permite gestionar proveedores y productos, registrar entradas y salidas, y consultar el stock. Durante la demostración explicaré cómo evitamos un saldo negativo cuando se registran salidas simultáneas y qué sigue funcionando cuando cae un servicio.

## 2. Arquitectura y datos · 1 minuto

**En pantalla.** Muestra el [diagrama de microservicios](diagrama-microservicios.md), el [panel de Eureka](http://localhost:8761) y el [diagrama entidad–relación](diagrama-entidad-relacion.png).

> El navegador y Postman llaman al Gateway por el puerto 8080. El Gateway usa Eureka para localizar Proveedor, Producto y Movimiento. Esos tres servicios y el Gateway aparecen registrados en Eureka. Config Server suministra la configuración de cada perfil. Cada servicio de dominio es dueño de su esquema MySQL.
>
> En el diagrama, un proveedor puede tener muchos productos y un producto puede tener muchos movimientos. Las líneas discontinuas representan referencias por ID que se consultan por API. Los esquemas se mantienen independientes. En Movimiento, la tabla `producto_saldo` tiene como máximo una fila por producto. Esa fila sirve para el bloqueo. El saldo se obtiene de las entradas y salidas vigentes.

## 3. CRUD y OpenFeign · 1 minuto y 30 segundos

**En pantalla.** Abre [las pruebas de Postman](capturas/POSTMAN.md). Para la demostración en vivo, usa una corrida nueva de la colección en modo normal. Los IDs en las capturas son de esa ejecución documentada.

| Muestra | Qué señalar |
|---|---|
| Alta de movimiento, P07 | El cliente envía producto, tipo, cantidad y observación. El servidor asigna la fecha y responde 201. |
| Edición y anulación, P09 y P12–P13 | La observación cambia y la fecha queda igual. La anulación devuelve 204 y el historial de auditoría la muestra con `incluirAnulados=true`. |
| Producto y stock enriquecidos, P05 y P10 | Producto incluye los datos del proveedor. El stock incluye el nombre y el mínimo que devuelve Producto. |

> Para conservar el historial, el PUT de Movimiento cambia la observación y el DELETE marca la anulación. Si anular una entrada dejaría el saldo negativo, la API responde 422. OpenFeign permite verificar la comunicación en el JSON. En el stock general, Movimiento consulta una vez el catálogo activo y cruza la respuesta con sus totales locales. Por eso los productos sin movimientos aparecen con saldo cero.

## 4. Concurrencia · 50 segundos

**En pantalla.** Muestra la [evidencia de concurrencia](evidencias/concurrencia.txt) o ejecuta desde la raíz `./scripts/test-concurrencia.ps1` en PowerShell 7.

> Dos solicitudes simultáneas podrían leer el mismo saldo. La operación adquiere un bloqueo pesimista por producto dentro de la transacción. La segunda solicitud espera y valida el saldo confirmado antes de guardar. En la prueba había diez unidades y se enviaron ocho salidas de cuatro unidades. Dos se aceptaron, seis respondieron 422 y el stock quedó en dos.

## 5. Tolerancia a fallos · 1 minuto y 30 segundos

**En pantalla.** Usa P05, P16 y P17 para mostrar la comparación. Si vas a simularla en vivo, ejecuta `./scripts/demo-circuit-breaker.ps1` desde una sesión con las credenciales locales configuradas. El script restaura Proveedor y registra las transiciones. [Evidencia de la caída](evidencias/circuit-breaker-proveedor-service.txt).

> Cuando Proveedor está disponible, el GET de Producto responde con sus datos completos. Durante la caída sigue respondiendo 200 con el producto local y marca el proveedor como no disponible. Crear un producto devuelve 503 porque esa escritura requiere validar el proveedor.
>
> Al principio, el circuito está en CLOSED y permite las llamadas. Cuando alcanza el umbral de fallos, cambia a OPEN y deja de enviar llamadas temporalmente. Pasada la espera, HALF_OPEN admite dos llamadas de prueba. Si se recupera la dependencia, vuelve a CLOSED. En Movimiento se aplica la misma idea. Durante la caída de Producto se conserva el saldo local y el indicador de mínimo queda desconocido.

## 6. Cierre · 40 segundos

> El sistema integra descubrimiento, enrutamiento, comunicación y tolerancia a fallos. El CRUD quedó verificado por el Gateway y la prueba concurrente mostró que el saldo se mantiene consistente. El entorno local se probó en dev y prod. El siguiente paso es desplegar los servicios y el frontend.

Para responder preguntas sobre los perfiles y el manejo de errores, usa la [guía de sustentación](sustentacion.md). Para preparar la sesión de demostración, consulta la [guía local](guia-ejecucion-local.md).
