# Despliegue de Inventario de almacén

## Docker Compose local

Docker Engine con Compose puede levantar MySQL, los seis módulos Java y el frontend. Ejecuta desde la raíz.

```powershell
$env:MYSQL_ROOT_PASSWORD = Read-Host 'Clave para MySQL de Compose' -MaskInput
docker compose config --quiet
docker compose up --build
```

Compose usa un volumen para MySQL e inicializa los tres esquemas con los cuatro SQL al crear el volumen. En un volumen existente, aplica los SQL si cambió el esquema. Los contenedores esperan la salud de sus dependencias y usan el perfil prod. Abre el frontend en http://localhost:5173, el Gateway en http://localhost:8080 y Eureka en http://localhost:8761.

Ejecuta `./scripts/smoke-test.ps1` para comprobar el Gateway. Detén el entorno con `docker compose down`, que conserva el volumen. Consulta la [tabla de variables](../README.md#perfiles-y-variables).

## Backend en Railway

1. Crea un proyecto y agrega MySQL 8.4. Mantén la conectividad privada y el volumen persistente. Desde la terminal SSH de la base, abre el cliente MySQL con una cuenta administradora y ejecuta `database/01-crear-bases.sql` a `database/04-esquema-movimiento.sql` en orden.
2. Crea los seis servicios desde el repositorio y conserva la raíz como contexto. Configura `RAILWAY_DOCKERFILE_PATH` para cada módulo. Por ejemplo, `/config-server/Dockerfile`.
3. Despliega Config Server con perfil `native` y puerto 8888. Comprueba `/actuator/health`.
4. Despliega Eureka con perfil `prod` y puerto 8761. Comprueba `/actuator/health`. Usa la red privada.
5. Configura en Proveedor, Producto, Movimiento y Gateway las siguientes variables. Ajusta las referencias con los nombres exactos de tus servicios Railway.

```text
SPRING_PROFILES_ACTIVE=prod
CONFIG_SERVER_URL=http://${{config-server.RAILWAY_PRIVATE_DOMAIN}}:8888
EUREKA_URL=http://${{eureka-server.RAILWAY_PRIVATE_DOMAIN}}:8761/eureka/
```

6. En cada servicio de dominio define `DB_USERNAME=${{MySQL.MYSQLUSER}}` y `DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}`. Su cuenta necesita permisos en el esquema correspondiente. Usa `bd_proveedor`, `bd_producto` o `bd_movimiento` en la URL JDBC de cada servicio.

```text
DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/bd_proveedor?connectionTimeZone=America/Lima
```

7. Despliega los tres servicios de dominio y confirma la salud y el registro. Registrar el servicio mediante su DNS privado usa `RAILWAY_PRIVATE_DOMAIN` de forma automática. Si debes escuchar en una red privada IPv6, define `SERVER_ADDRESS=::`. Conserva los puertos internos declarados por cada módulo.
8. Despliega Gateway. Habilita un dominio HTTPS con puerto de destino 8080 y configura `CORS_ALLOWED_ORIGINS` con el origen HTTPS del frontend. Comprueba `/actuator/health/liveness` y después `/api/proveedores` y un GET enriquecido de Producto. Limita el acceso público al período de demostración, ya que la API carece de autenticación.

Usa una réplica de cada servicio para la demostración. Las imágenes limitan el heap al 55% de la memoria disponible. Puedes reducir las conexiones con `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=4` y `SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=1`. Usa la red privada y detén los servicios al terminar la demostración si se cobra por consumo.

[Dockerfiles en Railway](https://docs.railway.com/builds/dockerfiles) · [Variables](https://docs.railway.com/variables/reference) · [MySQL en Railway](https://docs.railway.com/databases/mysql).

## Frontend en Vercel

1. Importa el repositorio y selecciona `frontend` como directorio raíz. Usa Vite, `npm run build` y el directorio de salida `dist`.
2. Define `VITE_API_URL` con la URL HTTPS del Gateway sin `/api`. Vuelve a desplegar después de cambiarla. `frontend/vercel.json` permite abrir directamente una ruta React.
3. Abre la URL pública y prueba las pantallas de proveedores, productos y movimientos. Ante un error CORS, confirma el origen en `CORS_ALLOWED_ORIGINS` y reinicia Gateway.

[Vite y SPA en Vercel](https://vercel.com/docs/frameworks/frontend/vite).
