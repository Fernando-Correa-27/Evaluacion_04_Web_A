# Bitácora de la Evaluación 04

| Fecha | Síntoma | Causa observada | Solución aplicada |
|---|---|---|---|
| 2026-12-01 | La consulta a MySQL devuelve acceso denegado y el puerto 3306 no responde desde la sesión restringida. | El servicio MySQL84 estaba activo, pero la sesión restringida no podía consultar el administrador de servicios ni conectar al puerto. | Se verificó en la ejecución con permisos ampliados y se aplicaron los esquemas sin el usuario opcional. |

La línea base compiló y pasó 15 pruebas Maven.

## Precisión de las fechas de movimiento

El 1 de diciembre de 2026, la prueba de humo detectó que la fecha devuelta por POST difería de la leída por GET o PUT. Java generaba fracciones de segundo y MySQL almacenaba la columna DATETIME sin fracciones. El servidor ahora asigna la fecha con precisión de segundos antes de guardar y responder.

## Recompilación con un JAR en uso

El 1 de diciembre de 2026, Maven no pudo renombrar el JAR de Movimiento durante la fase de reempaquetado. Windows mantenía abierto el artefacto en la JVM en ejecución. Se detuvo el proceso de la copia y las comprobaciones intermedias posteriores arrancaron desde una copia de ejecución situada en logs.

## URL del frontend en el perfil dev

El 1 de diciembre de 2026, el Gateway rechazó una URI vacía al crear la ruta local. PowerShell había expandido el marcador de la variable al editar el YAML. La ruta de desarrollo lee FRONTEND_URL con su valor predeterminado directamente desde Spring.

## Estado del circuito en Actuator

El 1 de diciembre de 2026, la primera demostración obtuvo 404 en la ruta de salud por nombre de circuito. El módulo Resilience4j para Boot 4 publica la salud agregada en /actuator/health/circuitBreakers y el mapa de estados en /actuator/circuitbreakers. La demostración ahora lee el estado del mapa y decodifica el contenido de Actuator cuando PowerShell lo recibe como bytes.

## Compatible con H2 para pruebas JPQL

El 1 de diciembre de 2026, H2 rechazó DATETIME al crear la tabla en su modo estándar y la prueba de repositorio falló. La prueba JPA usa una base en memoria con MODE=MySQL y conserva ese datasource. La verificación de concurrencia se mantuvo contra MySQL 8.4.

## Artefactos de pruebas al cambiar de JDK

El 1 de diciembre de 2026, al ejecutar las pruebas con JDK 21, Maven reutilizó clases de Config Server y Eureka generadas por la línea base para JDK 25. La versión de bytecode impidió que Surefire las cargara. Se regeneraron los target con clean y se mantuvo Java 21 como objetivo de todos los módulos.

## Configuración aislada en pruebas

El 1 de diciembre de 2026, al quitar optional de la importación, los tests de Spring fallaron al desactivar el cliente mediante anotaciones. El import obligatorio seguía presente en el YAML de ejecución y el resolutor estándar no reconocía la ubicación configserver. Se añadió un YAML de prueba al classpath de Maven para iniciar esos contextos sin Config Server ni Eureka.

## Visibilidad del registro en producción

El 1 de diciembre de 2026, el registro de Producto devolvió 204 a Eureka, pero el script de arranque agotó su espera antes de que se actualizara la respuesta cacheada del registro. Se redujo a cinco segundos el intervalo de actualización de esa caché y se amplió la espera a 45 intentos. El servidor mantiene la autoprotección de Eureka en prod.

## Sonda de Vite en Windows

El 1 de diciembre de 2026, Vite inició en 127.0.0.1:5173, pero PowerShell agotaba la sonda a localhost en dos segundos. Se reprodujo un timeout de 2030 ms con localhost y HTTP 200 en 32 ms con 127.0.0.1. El script usa la dirección IPv4 en la comprobación de Vite.
