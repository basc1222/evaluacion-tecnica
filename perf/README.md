# Medición del endpoint de trazabilidad (antes y después de paginar)

## Qué se midió y cómo

Se reprodujo el contenedor del incidente (`MSKU7730412`) con **412.880 eventos** (1.212 de custodia y 411.668 de posición, desde 2021-08-14) y se simuló al consumidor `auditor-preca`: **78 solicitudes**, una por intervalo, sin esperar a que termine la anterior y sin timeout de cliente. Junto a cada solicitud pesada se lanza una **sonda** (`GET /contenedores/TGHU4471201/trazabilidad`, el contenedor de 36 filas del log) para ver qué sienten los demás usuarios.

- Servicio: `java -Xmx512m -jar ... --spring.profiles.active=perf --preca.worker.enabled=false` (Java 21, H2 en memoria, misma máquina que el cliente).
- Script: `perf/run.sh <etiqueta> <ruta> [solicitudes] [intervalo] [base_url]` (bash + curl). Resultados crudos en `perf/results/`.
- **Intervalo comprimido:** el incidente real tuvo una solicitud cada 30 s durante 39 min. Aquí se usó **1 s** para que la prueba dure minutos. La carga por solicitud es la misma, pero la presión por unidad de tiempo es mayor. Los números no son comparables 1 a 1 con producción.
- **"Antes"** es el endpoint `/perf/legacy/...` (solo existe con el perfil `perf`): carga todos los eventos del contenedor y los convierte a la respuesta, como lo hacía el servicio del incidente. **"Después"** es el endpoint real.

```bash
./gradlew bootJar
java -Xmx512m -jar build/libs/custodia-precintos-0.0.1-SNAPSHOT.jar --spring.profiles.active=perf --preca.worker.enabled=false
perf/run.sh after-trip     "/contenedores/MSKU7730412/trazabilidad" 78 1
perf/run.sh after-history  "/contenedores/MSKU7730412/trazabilidad?desde=2021-08-14T00:00:00Z&hasta=2026-11-03T00:00:00Z&size=200" 78 1
perf/run.sh before-legacy  "/perf/legacy/contenedores/MSKU7730412/trazabilidad" 78 1   # reiniciar la app antes
```

## Después de paginar (endpoint real)

Las 78 solicitudes se completaron en los dos escenarios.

| Escenario | Solicitudes pesadas (ok / total) | p50 | p95 | máx | Tamaño medio | Sonda p95 | Sonda máx |
|---|---|---|---|---|---|---|---|
| Viaje vigente (por defecto) | 78 / 78 | 0,011 s | 0,022 s | 0,366 s | 0,2 KB | 0,018 s | 0,285 s |
| Historial máximo permitido (`desde`/`hasta`, `size=200`) | 78 / 78 | 0,246 s | 0,328 s | 0,481 s | 28,9 KB | 0,012 s | 0,022 s |

Aun pidiendo el historial completo del contenedor, una respuesta nunca supera una página de 200 eventos (unos 29 KB, frente a los 118 MB del incidente) y las demás consultas siguen respondiendo en milisegundos.

## Antes de paginar (endpoint legacy): prueba interrumpida a propósito

**La prueba del "antes" no se dejó correr hasta las 78 solicitudes. Se interrumpió en cuanto se confirmó la degradación y el fallo del servicio.** Esto es una decisión de tiempo, no un dato que falte: en el incidente real nadie dejó el sistema degradado 39 minutos para juntar más datos; se intervino en cuanto se confirmó el problema. Aquí se hizo lo mismo, y con lo medido ya hay evidencia suficiente.

Lo que se midió antes de detenerla (`perf/results/before-legacy-*.txt`):

| Medición | Resultado |
|---|---|
| Sondas (consulta pequeña de 36 filas) que alcanzaron a responder | 4 sondas, entre 0,019 s y 0,224 s |
| Sondas siguientes | 5 sondas legibles con **timeout a los 20 s** (código `000`, sin respuesta). Desde ahí el servicio no atendió ni las consultas pequeñas |
| Solicitudes pesadas completadas | Una terminó con **HTTP 500 a los 112,2 s** (cuerpo de error de 150 bytes). Otras dos líneas del archivo quedaron ilegibles porque varios `curl` en segundo plano escribieron a la vez; no se interpretan |
| Estado final del proceso | **Murió con `java.lang.OutOfMemoryError: Java heap space`** (en el log aparece en el servlet de Tomcat y también en los hilos `HttpClient-1-SelectorManager`, `http-nio-8080-Acceptor` y `http-nio-8080-Poller`) |

Con 512 MB de heap bastaron unas pocas solicitudes pesadas simultáneas para dejar sin servicio al proceso completo, incluidas las consultas de 36 filas y, por extensión, cualquier instalación o retiro. Es el mismo patrón del log del 3 de noviembre: respuestas cada vez más lentas, solicitudes que se acumulan, `OutOfMemoryError` y servicio caído, sin que ninguna de las otras operaciones tenga culpa.

## Limitaciones

- Una sola ejecución por escenario, sin repeticiones ni estadística formal.
- Cliente y servidor comparten máquina y CPU; H2 en memoria no tiene la latencia de una base real.
- Heap de 512 MB (el incidente tuvo 4 GB al final): con más heap el colapso llega más tarde, pero la respuesta de 118 MB por solicitud sigue siendo el problema.
- Intervalo de 1 s en lugar de 30 s (ver arriba).
