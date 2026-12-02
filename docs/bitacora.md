# Bitácora de la Evaluación 04

| Fecha | Síntoma | Causa observada | Solución aplicada |
|---|---|---|---|
| 2026-12-01 | La consulta a MySQL devuelve acceso denegado y el puerto 3306 no responde desde la sesión restringida. | El servicio MySQL84 estaba activo, pero la sesión restringida no podía consultar el administrador de servicios ni conectar al puerto. | Se verificó en la ejecución con permisos ampliados y se aplicaron los esquemas sin el usuario opcional. |

La línea base compiló y pasó 15 pruebas Maven.
