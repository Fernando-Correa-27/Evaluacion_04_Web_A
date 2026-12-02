# Inventario de almacén | Evaluación N.º 04

| Dato | Valor |
|---|---|
| Estudiante | Correa Huincho Fernando Luis |
| Sección | A |
| Curso | Desarrollo de Aplicaciones Web Avanzado (Microservicios) |
| Laboratorio | 06 · Inventario de almacén |
| Docente | Ricardo Coello Palomino |

El sistema gestiona proveedores, productos y movimientos. El Gateway centraliza el acceso a las API. Eureka permite que el Gateway y los clientes OpenFeign resuelvan los servicios por nombre. Los servicios usan Spring Boot 4.1.2, Spring Cloud 2025.1.4, Java 21 y MySQL 8.4. La interfaz usa React 19 y Vite.

## Arquitectura

| Proceso | Puerto local | Responsabilidad | Esquema |
|---|---:|---|---|
| Config Server | 8888 | Configuración centralizada por perfil | — |
| Eureka | 8761 | Registro y descubrimiento | — |
| Gateway | 8080 | Enrutamiento `lb://` y CORS | — |
| Proveedor | 8081 | CRUD y baja lógica | `bd_proveedor` |
| Producto | 8082 | CRUD y consulta de proveedores mediante OpenFeign | `bd_producto` |
| Movimiento | 8083 | Historial, anulación, stock y consulta de productos mediante OpenFeign | `bd_movimiento` |
| Frontend | 5173 | Panel de inventario | — |

[Diagrama de microservicios](docs/diagrama-microservicios.md), [diagrama entidad–relación](docs/diagrama-entidad-relacion.png) y [YAML de Config Server](config-server/src/main/resources/config-data/). Las líneas discontinuas del diagrama entidad–relación representan referencias lógicas entre esquemas, sin claves foráneas físicas.

## Ejecución local en Windows

Necesitas PowerShell 7, JDK 21, Git, Node.js compatible con Vite 8 (por ejemplo, 22.12 o superior) y MySQL 8.4. Maven Wrapper descarga Maven. El [procedimiento local](docs/guia-ejecucion-local.md) detalla el esquema, las credenciales y la resolución de errores.

1. Ejecuta en MySQL los archivos SQL de `database/01` a `database/04` en orden. Para una base de Evaluación 03, vuelve a aplicar `04-esquema-movimiento.sql` para añadir la columna y la tabla de control.
2. Configura `DB_USERNAME` y `DB_PASSWORD` en la sesión o mediante un `.env` local ignorado por Git. Usa `.env.example` como plantilla.
3. Compila, ejecuta pruebas y arranca desde la raíz.

```powershell
npm --prefix frontend ci
.\mvnw.cmd -DskipTests package
.\mvnw.cmd test
.\scripts\start-all.ps1 -SkipBuild
```

El script espera la salud de los seis procesos Java, el registro de los cuatro clientes en Eureka y una respuesta HTTP de Vite. Abre el frontend en [localhost:5173](http://localhost:5173) y Eureka en [localhost:8761](http://localhost:8761). Para cargar datos de muestra ejecuta `./scripts/seed-demo.ps1`. Para detener los procesos registrados ejecuta `./scripts/stop-all.ps1`.

## Perfiles y variables

| Perfil | Uso | Persistencia |
|---|---|---|
| `dev` | Arranque local, ruta Vite en Gateway, detalles de Actuator y expiración rápida en Eureka. | MySQL con `ddl-auto=update` |
| `prod` | Docker Compose y despliegue. Eureka conserva su autoprotección. | MySQL con `ddl-auto=validate`. Aplica los SQL antes de iniciar. |
| `native` | Perfil interno de Config Server para servir YAML del classpath. | — |

Maven ejecuta los tests con dobles o H2 según el caso. La prueba de concurrencia se ejecuta por separado contra la aplicación con MySQL.

| Variable | Uso o valor local predeterminado |
|---|---|
| `DB_USERNAME`, `DB_PASSWORD` | Credenciales MySQL para los servicios de dominio. |
| `DB_PROVEEDOR_URL`, `DB_PRODUCTO_URL`, `DB_MOVIMIENTO_URL` | JDBC por servicio. Cada una tiene prioridad sobre `DB_URL`. |
| `DB_URL` | JDBC para una instancia individual. Si falta, cada servicio usa su esquema en `localhost:3306`. |
| `SPRING_PROFILES_ACTIVE` | `dev` o `prod` para los clientes. Config Server usa `native`. |
| `CONFIG_SERVER_URL` | `http://localhost:8888`. La importación es obligatoria, con seis intentos por carga. |
| `EUREKA_URL` | `http://localhost:8761/eureka/`. |
| `EUREKA_INSTANCE_HOSTNAME`, `EUREKA_INSTANCE_SUFFIX` | Host anunciado y sufijo único por instancia. En Railway se usa `RAILWAY_PRIVATE_DOMAIN` si falta el host explícito. |
| `EUREKA_PREFER_IP_ADDRESS` | `false`. Permite anunciar la IP cuando la red lo requiere. |
| `EUREKA_HEARTBEAT_SECONDS`, `EUREKA_EXPIRATION_SECONDS`, `EUREKA_FETCH_SECONDS` | `5`, `15` y `5` segundos, respectivamente. |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos separados por coma. Por defecto `http://localhost:5173`. |
| `FRONTEND_URL` | Destino del frontend local en Gateway dev. Por defecto `http://localhost:5173`. |
| `VITE_API_URL` | Gateway que usa React. Por defecto `http://localhost:8080`. Vite lo incorpora durante la compilación. |
| `ACTUATOR_HEALTH_DETAILS` | `always` en dev y `never` en prod para los servicios con circuitos. |
| `SERVER_PORT`, `SERVER_ADDRESS` | Puerto y dirección de escucha de Spring Boot cuando el entorno requiere valores distintos. |
| `MYSQL_ROOT_PASSWORD` | Contraseña de la base del entorno local Docker Compose. |

Los tiempos de OpenFeign son 1500 ms para conexión y 2500 ms para lectura. El registro Eureka muestra IDs con la forma `servicio:host:puerto`.

## API REST

Ejecuta las operaciones del inventario con base `http://localhost:8080`. Las rutas de Eureka y Actuator sirven para observar la infraestructura.

| Recurso | Método y ruta |
|---|---|
| Proveedor | `GET/POST /api/proveedores`, `GET/PUT/DELETE /api/proveedores/{id}`. Listado activo por defecto. `?activo=false` lista bajas. |
| Producto | `GET/POST /api/productos`, `GET/PUT/DELETE /api/productos/{id}`. Filtros `activo` y `proveedorId`. El listado y el detalle incluyen `proveedor`. |
| Catálogo para Feign | `GET /api/productos/catalogo` lista activos y `GET /api/productos/{id}/referencia` devuelve el mínimo, nombre y estado del producto. |
| Movimiento | `GET/POST /api/movimientos`, `GET/PUT/DELETE /api/movimientos/{id}`. Filtros `productoId`, `tipo`, `desde`, `hasta` e `incluirAnulados`. |
| Kardex y stock | `GET /api/movimientos/producto/{id}` (admite `incluirAnulados`), `GET /api/movimientos/producto/{id}/stock` y `GET /api/movimientos/stock`. |

Ejemplo de creación de movimiento.

```json
{"productoId":1,"tipo":"ENTRADA","cantidad":50,"observacion":"Compra inicial"}
```

El servidor asigna la fecha. Para editar envía `{"observacion":"Factura confirmada"}` en PUT. DELETE realiza una anulación lógica que puede repetirse con 204. El detalle por ID permite auditar anulados. Los listados los muestran con `?incluirAnulados=true`. La anulación de una entrada devuelve 422 si deja saldo negativo.

| HTTP | Significado |
|---:|---|
| 200 / 201 / 204 | Consulta o edición, creación con `Location`, o baja lógica. |
| 400 | DTO, tipo, filtro o valor inválido. |
| 404 | Recurso o referencia inexistente. |
| 409 | Código o documento duplicado. |
| 422 | Referencia inactiva, saldo insuficiente o anulación que dejaría saldo negativo. |
| 503 | La validación de una referencia requiere un servicio remoto que no responde. |

## Resiliencia y concurrencia

`producto-service` protege sus llamadas a Proveedor con el circuito `proveedorService`. `movimiento-service` usa `productoService` para el catálogo y el detalle. En cada circuito se requieren cuatro llamadas para evaluar un umbral de fallos del 50%. Al abrirse, espera diez segundos antes de admitir dos llamadas de prueba. Un 404 esperado se excluye del conteo de fallos.

Durante una caída, el producto se devuelve con `proveedor.disponible=false`. El stock conserva los totales locales y devuelve nombre `No disponible`, mínimo nulo y `bajoMinimo=null`. Si el catálogo está caído, el listado de stock usa los productos identificables por sus movimientos vigentes. Al recuperarse incluye todos los activos, incluso con saldo cero. Crear o actualizar un producto y registrar un movimiento requieren validar la referencia y devuelven 503 durante la caída.

Los endpoints `/actuator/circuitbreakers` y `/actuator/circuitbreakerevents` están en los puertos internos 8082 y 8083. El indicador de `/actuator/health/circuitBreakers` permite observar el estado. La sonda `/actuator/health/liveness` permite distinguir un proceso vivo de una dependencia abierta.

El saldo se calcula con entradas menos salidas vigentes. La transacción de creación y anulación adquiere un bloqueo pesimista en `producto_saldo` antes de validar cantidades. El alta atómica de esa fila cubre dos primeros movimientos simultáneos y cada producto tiene su propio bloqueo.

## Pruebas y evidencias

```powershell
.\scripts\smoke-test.ps1
.\scripts\test-concurrencia.ps1
npm run export:postman
npx newman run docs/postman/Inventario-Almacen.postman_collection.json -e docs/postman/Inventario-Local.postman_environment.json
.\scripts\demo-circuit-breaker.ps1
.\scripts\demo-circuit-breaker.ps1 -Dependencia producto-service
```

- [Arranque, salud y registro](docs/evidencias/arranque-local.txt) y [captura de Eureka](docs/capturas/01-eureka-servicios-up.png). [Arranque y CORS en prod](docs/evidencias/arranque-prod.txt).
- [Pruebas Maven](docs/evidencias/maven-test.txt), [prueba de humo](docs/evidencias/smoke-test.txt) y [concurrencia en MySQL](docs/evidencias/concurrencia.txt).
- [Colección Postman](docs/postman/Inventario-Almacen.postman_collection.json), [resultado Newman](docs/evidencias/newman-resultado.txt) y [reporte HTML](docs/evidencias/newman-reporte.html).
- [Caída de Proveedor](docs/evidencias/circuit-breaker-proveedor-service.txt), [caída de Producto](docs/evidencias/circuit-breaker-producto-service.txt) y [capturas de esas ejecuciones](docs/capturas/). [Newman con Proveedor caído](docs/evidencias/newman-fallback-proveedor.txt) y [Newman con Producto caído](docs/evidencias/newman-fallback-producto.txt).
- [Esquemas MySQL](docs/evidencias/mysql-esquemas.txt), [reintentos de Config Server](docs/evidencias/config-server-reintentos.txt), [prueba de la interfaz](docs/evidencias/frontend-ui.txt) y [configuración de Compose](docs/evidencias/compose-validacion.txt).
- [Capturas de Postman de escritorio](docs/capturas/POSTMAN.md), [bitácora](docs/bitacora.md), [conclusiones](docs/conclusiones.md) y [guía de sustentación](docs/sustentacion.md) y [guion de exposición](docs/guion-exposicion.md).

## Docker Compose y despliegue

Define `MYSQL_ROOT_PASSWORD` en la sesión y ejecuta `docker compose up --build` en un entorno con Docker Engine y Compose. Consulta [la guía de despliegue](docs/despliegue.md) para inicializar MySQL y desplegar en Railway y Vercel. El entorno nativo se verificó en dev y prod. Se validó el archivo de Compose. Quedan pendientes el arranque en contenedores y el despliegue público.

## Decisiones y alcance

- La baja de un proveedor conserva los productos asociados. No se consulta Producto desde Proveedor para evitar una dependencia circular. Las escrituras posteriores en el catálogo validan que el proveedor esté activo.
- Movimiento admite editar la observación y conserva producto, tipo, cantidad y fecha. La anulación protege el historial y ajusta el saldo.
- Las relaciones entre servicios se resuelven mediante identificadores lógicos y API. Cada servicio persiste en su propio esquema.
- Durante una caída, se permiten lecturas degradadas con datos locales. Las escrituras que necesitan verificar una referencia fallan con 503.
- La aplicación carece de autenticación de usuarios y de transacciones distribuidas. El despliegue de la evaluación debe limitar el acceso de demostración a los destinatarios previstos.
