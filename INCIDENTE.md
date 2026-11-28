# Incidente del 3 de noviembre (39 minutos sin registrar instalaciones)

Análisis hecho solo con el extracto de logs y métricas entregado. No se tuvo acceso al código de `custodia-legacy`, así que lo que sigue sobre el mapper y las consultas es inferencia a partir de los logs, y se indica como tal.

## Resumen

Un consumidor externo (`auditor-preca`) pidió cada 30 segundos, sin timeout de cliente, la trazabilidad completa del contenedor `MSKU7730412`: 412.880 filas y 118 MB por respuesta. Cada consulta cargaba todo en memoria y retenía una conexión del pool durante varios segundos. El heap y el pool se agotaron, `POST /instalaciones` y `POST /retiros` dejaron de conseguir conexión y fallaron con 503. El servicio volvió a la normalidad 2 minutos después de suspender la credencial del auditor.

## Hipótesis descartadas

### 1. El despliegue de las 09:55 (v4.18.2)

El cambio era la plantilla del correo de confirmación al cliente. No toca trazabilidad, pool ni base de datos.

| Evidencia | Hora | Qué muestra |
|---|---|---|
| `GET .../TGHU4471201/trazabilidad filas=36 dur=84ms` | 09:58:40 | 3 minutos después del despliegue la trazabilidad funciona con tiempos normales. |
| `db.cpu=38% pool.activas=12/40 heap=41% gc.pausa.p99=35ms` | 10:00:00 | 5 minutos después del despliegue las métricas están sanas. |
| Primera degradación: consulta de 6.420 ms con 412.880 filas | 10:00:31 | Empieza con la primera consulta del auditor, no con el despliegue. |
| Rollback a v4.18.1 | 10:08:12 | Después del rollback no mejora nada: a las 10:11:40 la misma consulta tarda 6.980 ms, a las 10:14:00 hay `pool 38/40, en_espera=22, heap=91%` y a las 10:14:05 sigue el error 503 por pool agotado. |

El rollback no cambió el síntoma, así que la versión desplegada no era la causa.

### 2. Lentitud de PRECA

Los 6.900 ms (10:02:14) y 7.400 ms (10:04:40) de las llamadas a PRECA son reales, pero son consecuencia y no causa:

- **El primer fallo no depende de PRECA.** Los errores son `sin conexión disponible en el pool` y `espera_conexion=4100ms`: el servicio no consigue conexión local. `POST /retiros` falla igual a las 10:05:20 por el mismo motivo, y según el contrato el retiro no llama a PRECA. La trazabilidad tampoco lo hace y también falla (OutOfMemoryError a las 10:05:02).
- **PRECA sí respondió.** A las 10:02:14 el POST tardó 6,9 s pero devolvió `radicado=R-26-0558120`. A las 10:04:40 devolvió 503 después de 7,4 s.
- **Los tiempos de PRECA coinciden con nuestro propio ahogo.** A las 10:02:00 el GC ya pausaba 820 ms (p99) con heap al 78 %. Una llamada medida desde un proceso que está en GC prolongado y sin hilos libres se ve lenta aunque el servidor remoto no lo sea.
- **PRECA lo descartó:** a las 10:16:30 informa "lentitud normal de hora pico; sin incidente abierto".
- **El servicio se recuperó sin ningún cambio en PRECA:** a las 10:40:00 `pool 9/80, heap=52%, gc p99=60ms` y a las 10:41:02 una instalación tarda 410 ms.

Lo que sí hizo PRECA fue amplificar el daño: las 37 notificaciones tardías y las 11 duplicadas (10:44:00) salen de reintentar el POST después de un timeout o un 503 sin consultar antes si el aviso ya existía (PRECA no deduplica). Eso se corrige en la Parte 2.

### 3. Falta de capacidad (hipótesis implícita en la acción de las 10:21)

Se subió el pool de 40 a 80 y el heap a 4 GB. El resultado a las 10:26:00 fue `pool 80/80, en_espera=40, heap=95%` y a las 10:27:15 un nuevo `OutOfMemoryError` en el mismo punto. Más recursos solo retrasaron el problema porque la respuesta no tiene límite.

La base de datos tampoco era el cuello de botella: `db.cpu` se mantuvo entre 38 % y 47 % durante todo el incidente.

## Causa raíz

**Un endpoint de trazabilidad sin paginación ni límite de periodo, consultado cada 30 segundos y sin timeout por un cliente externo, sobre un contenedor con un historial enorme.**

Evidencia:

1. **Tamaño del historial.** A las 10:30:00: `eventos MSKU7730412: custodia=1212 posicion=411668 primer_evento=2021-08-14`. Son 412.880 eventos (1.212 + 411.668), que coincide exactamente con `filas=412880` de cada consulta. El 99,7 % son eventos de posición (uno cada 5 minutos, solo precintos electrónicos) y desde 2021-08-14 acumulan 5 años. La consulta usa `INDEX RANGE SCAN IDX_EVENTO_CONTENEDOR (contenedor=:1)` filtrando solo por contenedor: no hay rango de fechas ni límite.
2. **Frecuencia.** A las 10:33:00: `consumidor=auditor-preca solicitudes=78/39min intervalo_cliente=30s timeout_cliente=ninguno`. 78 solicitudes en 39 minutos es una cada 30 s. Al no tener timeout, el cliente seguía mandando mientras las anteriores no terminaban.
3. **Qué pasa justo después de cada consulta (heap y pool).** Cada consulta pesa 118 MB de respuesta. Los tiempos crecen y se superponen (`dur` de 6,4 s → 7,1 → 8,9 → 11,4 → 14,0 → 17,8 → 21,4 s; `en_curso=3` a las 10:03:01 y `en_curso=4` a las 10:03:31). Las métricas lo reflejan:

   | Hora | pool activas | en espera | heap | GC pausa p99 |
   |---|---|---|---|---|
   | 10:00:00 (antes de la primera consulta) | 12/40 | 0 | 41 % | 35 ms |
   | 10:02:00 | 27/40 | 0 | 78 % | 820 ms |
   | 10:04:00 | 40/40 | 31 | 93 % | 2.900 ms |
   | 10:06:00 | 40/40 | 58 | 97 % | 4.100 ms |

   Las consultas retienen conexiones y memoria durante varios segundos. Antes de que se liberen llegan otras, el heap no baja y el GC pausa cada vez más. Las instalaciones y retiros, que son cortos, se quedan esperando una conexión que nunca queda libre y devuelven 503.
4. **Dónde explota.** `java.lang.OutOfMemoryError: Java heap space at TrazabilidadMapper.aDto(TrazabilidadMapper.java:88)` (10:05:02 y otra vez 10:27:15 con 4 GB). El fallo está en el mapper que convierte la lista completa de filas en DTOs: mientras la lista de filas sigue en memoria, crea una segunda copia de 412.880 objetos más la respuesta de 118 MB. Es inferencia, pues no tenemos ese código, pero el punto exacto del error y el tamaño de la respuesta apuntan a materializar todo el historial.
5. **Prueba de intervención.** A las 10:38:00 se suspende la credencial `auditor-preca`. A las 10:40:00 el servicio está sano (`db.cpu=29%, pool 9/80, en_espera=0, heap=52%, gc 60ms`) y a las 10:41:02 una instalación tarda 410 ms. Quitar solo ese tráfico resolvió el incidente.

Impacto: ventana entre 10:02:44 (primer `WARN` de `POST /instalaciones` con 5 s) y 10:41:02, es decir, unos 39 minutos; 214 instalaciones rechazadas que las terminales reenviaron; 37 avisos tardíos y 11 duplicados a PRECA. En esa ventana también hubo un `POST /retiros` rechazado (10:05:20): un retiro o novedad que no se registra es el caso más grave para el negocio.

## Qué hice en mi servicio para que no se repita

| Medida | Dónde |
|---|---|
| Trazabilidad siempre paginada: `page` y `size` (por defecto 50, máximo 200). Un `size` mayor se rechaza con 422. | `PageSpec`, `ContainerController` |
| Sin rango explícito solo devuelve el viaje vigente: desde la primera instalación de la declaración más reciente del contenedor. Pedir historia exige `desde` y `hasta` (y sigue paginado). | `GetTraceabilityUseCase` |
| Nunca se carga el historial: la consulta usa `Slice` (lee `size + 1` filas, sin `count(*)`) y devuelve `X-Has-More`. | `CustodyEventRepositoryAdapter` |
| Los eventos de posición no forman parte de la trazabilidad (son el 99,7 % de las filas). El tipo `POSICION` existe en el modelo pero el endpoint filtra solo los tipos de custodia. | `CustodyEventRepositoryAdapter` |
| Índice `(container, occurred_at)` para recorrer solo la ventana pedida. | `CustodyEventEntity` |
| `POST /instalaciones` no espera a PRECA: el aviso se radica en segundo plano. PRECA lento ya no retiene hilos ni conexiones del pool de la instalación. | `PrecaNoticeWorker` |
| Timeouts duros al hablar con PRECA (2 s conexión, 3 s lectura) y GET antes de cada POST para no duplicar avisos. | `PrecaRestClients`, `SendPrecaNoticeUseCase` |
| El retiro registra la novedad en una sola transacción y es idempotente ante reintentos de la terminal. | `WithdrawSealUseCase` |

Medición antes y después: ver [perf/README.md](perf/README.md).

Lo que NO está cubierto y debería hacerse en el servicio real (también en [RIESGOS.md](RIESGOS.md)): límite de tasa por consumidor, `statement timeout` en la base de datos, alerta por tamaño de respuesta y por conexiones en espera, y aislar las consultas de lectura de terceros en un pool o réplica de lectura separados.
