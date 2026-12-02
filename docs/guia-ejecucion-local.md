# Ejecutar Inventario de almacén en Windows

Instala PowerShell 7, JDK 21, Node.js compatible con Vite 8, Git y MySQL 8.4. Clona el repositorio privado con una cuenta que tenga acceso. Ejecuta los comandos desde la raíz.

## MySQL

Comprueba `Test-NetConnection localhost -Port 3306`. Si el servicio está detenido, identifica el nombre con `Get-Service *MySQL*` e inícialo desde una terminal con permisos. Abre MySQL Workbench o inicia el cliente MySQL con `mysql --user=<usuario> --password` para introducir la clave de forma interactiva.

Ejecuta en orden `01-crear-bases.sql`, `02-esquema-proveedor.sql`, `03-esquema-producto.sql` y `04-esquema-movimiento.sql`, ubicados en [database](../database/). Si usas una cuenta distinta a la administradora, concédele permisos en los esquemas correspondientes. En dev necesita permisos de actualización de esquema. En prod aplica las migraciones previamente con una cuenta administradora.

Define las credenciales en la sesión de PowerShell. La contraseña se lee sin mostrarla.

```powershell
$env:DB_USERNAME = Read-Host 'Usuario MySQL'
$env:DB_PASSWORD = Read-Host 'Contraseña MySQL' -MaskInput
$env:SPRING_PROFILES_ACTIVE = 'dev'
```

## Arranque y pruebas

```powershell
npm --prefix frontend ci
.\mvnw.cmd -DskipTests package
.\mvnw.cmd test
.\scripts\start-all.ps1 -SkipBuild
.\scripts\smoke-test.ps1
```

Abre [el frontend](http://localhost:5173) y [Eureka](http://localhost:8761). Si deseas datos de muestra, ejecuta `./scripts/seed-demo.ps1`. Las [pruebas de concurrencia y resiliencia](../README.md#pruebas-y-evidencias) requieren el entorno iniciado. Para ejecutar las pruebas normales de Postman, importa colección y entorno, y conserva `cbMode=normal`. Consulta [las capturas de Postman de escritorio](capturas/POSTMAN.md) para reproducir las solicitudes de caída.

En Windows, detén el entorno con `./scripts/stop-all.ps1` antes de volver a empaquetar los JAR. Si el arranque falla, revisa `logs/<servicio>.log` y confirma que los puertos 5173, 8080–8083, 8761 y 8888 estén libres. Si Config Server falla, corrige su URL y vuelve a iniciar. Los clientes agotan los reintentos y cierran su proceso si la configuración sigue inaccesible.
