# Registro de decisiones — DS-BE-20261119-5kau

Inicio: 2026-11-28 10:19:10 · Fin de la Parte 1: 11:00:23 · Fin: 11:21:03

## Supuestos

| # | Supuesto | Por qué lo asumí | Qué cambiaría si es falso |
|---|---|---|---|
| S-01 | El serial es `PM-` o `PE-` seguido de exactamente 7 dígitos (`^(PM\|PE)-\d{7}$`). | Las 20 filas de la semilla siguen ese patrón. | Cambiar el regex en `Serial` y sus tests. |
| S-02 | La declaración tiene forma `DEX-AAAA-NNNNNN` o `DIM-AAAA-NNNNNN`. | Es la forma de todas las declaraciones de la semilla. | Cambiar el regex en `Declaration`. |
| S-03 | La cédula del conductor tiene entre 6 y 12 dígitos. El enunciado no da el formato. | Las cédulas de la semilla tienen 8 a 10 dígitos. | Cambiar el regex de `Driver`. |
| S-04 | Las horas del CSV semilla son hora de Colombia (`America/Bogota`, UTC-5). La API recibe fechas ISO-8601 con zona y el dominio guarda `Instant` (UTC). | El CSV no trae zona y PRECA pide `fecha_hora_utc`. | Cambiar `CSV_ZONE` en `SeedDataLoader`. |
| S-05 | Un contenedor puede tener varios precintos activos a la vez (la semilla lo muestra: `TGHU4471201` con `PM-0045103` y `PM-0045104`). En el retiro se usa la instalación activa cuyo serial coincide con el leído; si ninguna coincide, la novedad se aplica a la más reciente. | Aplicar "la instalación más reciente" a secas convertiría en novedad el retiro correcto del precinto más antiguo. | Si el negocio dice que es un solo precinto por contenedor, se simplifica `WithdrawSealUseCase`. |
| S-06 | Una novedad en retiro cierra la instalación del precinto afectado, además de pasarlo a `CON_NOVEDAD`. | `CON_NOVEDAD` nunca vuelve a instalarse, y dejarla abierta bloquearía para siempre la declaración del contenedor. | Dejarla abierta cambia `registerClosure` y la regla de declaración activa. |
| S-07 | Instalar un contenedor con una declaración distinta de la que tiene activa responde 409 (conflicto de estado). | El contrato solo define 409 para el precinto y 422 para datos inválidos; el caso es un conflicto con el estado actual. | Pasar a 422 en `RestExceptionHandler`. |
| S-08 | "Viaje vigente" = desde la primera instalación de la declaración más reciente del contenedor. | Los eventos no guardan la declaración; la instalación sí. | Guardar la declaración en el evento y filtrar por ella. |
| S-09 | Los eventos de posición no se devuelven en la trazabilidad. | Son el 99,7 % de las filas en el incidente y el contrato de la respuesta lista solo los 4 tipos de custodia. | Un endpoint propio paginado para posiciones. |
| S-10 | Los datos de la semilla se cargan como si ya estuvieran radicados en PRECA (`SEED-<serial>`), con operario `SEED`, celular `0000000000` y, para las instalaciones cerradas, cierre = fecha de instalación. | El CSV no trae radicado, celular ni fecha de cierre. Así un arranque no envía avisos históricos a PRECA. | Cargarlos como `PENDIENTE` si se quiere probar el worker con la semilla. |
| S-11 | Hay una sola instancia del servicio. | El worker y el circuit breaker viven en memoria. | Ver R2b en RIESGOS.md. |
| S-12 | La API propia no necesita autenticación. | No está en el contrato entregado. | Agregar Spring Security (R6b). |

## Decisiones

### D-01 H2 en memoria en lugar de PostgreSQL

- **Tema:** stack
- **Contexto:** El enunciado exige no gastar tiempo en infraestructura. Una base real obliga a levantar un servidor y migraciones.
- **Alternativas consideradas:** PostgreSQL con Docker; H2 en memoria.
- **Decisión:** H2 en memoria, con esquema generado por Hibernate (`create-drop`).
- **Por qué:** Un solo comando levanta todo. El acceso a datos queda detrás de gateways, así que el cambio de motor no toca el dominio.
- **Consecuencias y trade-offs:** Los datos se pierden al reiniciar. No se prueban características propias de PostgreSQL. Los índices existen en las entidades pero el plan de ejecución real no se midió en un motor de producción.
- **Dónde se ve:** `application.yml`, `build.gradle`, riesgo R7.

### D-02 Arquitectura hexagonal y ensamblado con `@Bean` explícitos

- **Tema:** arquitectura
- **Contexto:** El dominio no puede tener anotaciones de Spring. El enunciado deja elegir entre bean explícito o `@Service` con inyección por constructor.
- **Alternativas consideradas:** `@Service` en cada caso de uso (obliga a poner Spring en el dominio); `@Bean` en un `@Configuration`.
- **Decisión:** `@Bean` explícitos en `application/config/UseCaseConfig`.
- **Por qué:** Mantiene `domain/` sin framework y deja el ensamblado en un solo archivo, sin reglas de negocio.
- **Consecuencias y trade-offs:** Hay que registrar a mano cada caso de uso nuevo. Los adaptadores sí llevan anotaciones de Spring porque viven en `infrastructure/`.
- **Dónde se ve:** `UseCaseConfig`, `PrecaConfig`, `.kiro/steering/architecture.md`.

### D-03 Un solo 409 para "el precinto no existe" y "no está DISPONIBLE"

- **Tema:** diseño
- **Contexto:** `Seal.install()` se llama sobre un `Seal` que ya está cargado. El caso "no existe" lo decide el caso de uso cuando el gateway no lo encuentra, antes de que exista el objeto.
- **Alternativas consideradas:** Dos excepciones distintas con códigos distintos; una sola excepción.
- **Decisión:** `SealNotInstallableException` cubre ambos casos y el mensaje dice "does not exist or is not DISPONIBLE". Un conflicto de concurrencia al instalar también se traduce a ella.
- **Por qué:** El contrato define un único 409 ("el precinto no puede instalarse (no existe, o no está DISPONIBLE)"). Es una decisión consciente de simplicidad, no un descuido.
- **Consecuencias y trade-offs:** El cliente no distingue por el código de estado si el serial no existe o está usado; el mensaje del cuerpo sí lo dice de forma general.
- **Dónde se ve:** `InstallSealUseCase`, `SealNotInstallableException`, `RestExceptionHandler`.

### D-04 La novedad nunca se pierde: se guarda lo que reportó el operario sin tocarlo

- **Tema:** diseño
- **Contexto:** El enunciado dice, para el retiro: "se registra igual con exactamente lo que reportó el operario (serial leído y estado físico)" y "Nunca se pierde ni se descarta una novedad: documenta esto explícitamente, es un requisito crítico del negocio (la autoridad sanciona novedades perdidas)". Un `serial_leido` mal formado, si pasara por `Serial.of()`, produciría un error y la novedad se perdería.
- **Alternativas consideradas:** Reemplazar el campo `serial` del evento por un `String`; mantener `Serial` y devolver 422 si el formato es inválido; dos campos separados.
- **Decisión:** `CustodyEvent` tiene dos campos: `installedSeal` (`Serial`, opcional: el precinto que de verdad estaba instalado) y `reportedSerial` (`String`, siempre presente, el texto crudo del operario sin pasar por `Serial.of()`). El 422 en `/retiros` solo aplica a campos vacíos o a `estado_fisico` distinto de `INTACTO`/`DANADO`. El contenido de `serial_leido` nunca produce 422: si no corresponde al precinto instalado, se registra como novedad. El estado físico reportado, el operario y el precinto instalado quedan en el detalle del evento.
- **Por qué:** Se cumple el requisito crítico y se conserva el dato del precinto instalado para trazabilidad. Si no hay instalación activa, igual se guarda el evento (sin `installedSeal`).
- **Consecuencias y trade-offs:** El evento no tiene una columna estructurada para el estado físico; está en el texto del detalle. `serial` en la trazabilidad muestra lo que reportó el operario. Un retiro de un contenedor inexistente en la base se registra como novedad en vez de devolver 404.
- **Dónde se ve:** `CustodyEvent`, `WithdrawSealUseCase`, `WithdrawalRequest`, `CustodyEventEntity` (sin clave foránea a propósito), tests `WithdrawSealUseCaseTest` y `ApiIntegrationTest.malformedReadSerialIsRecordedAsNoveltyNotRejected`.

### D-05 No se implementa el dígito de control ISO 6346

- **Tema:** otro
- **Contexto:** El contenedor tiene 4 letras + 7 dígitos y el último es de control.
- **Alternativas consideradas:** Validar solo el formato (`^[A-Z]{4}\d{7}$`); calcular el dígito.
- **Decisión:** Solo el formato, por tiempo.
- **Por qué:** Lo pidió el enunciado y el cálculo no cambia la arquitectura.
- **Consecuencias y trade-offs:** Un contenedor mal digitado pero con formato válido se acepta (R10). Con más tiempo: asignar a cada letra su valor ISO (A=10, B=12, C=13, ... sin múltiplos de 11), multiplicar los 10 primeros caracteres por 2^posición (posición 0 a 9), sumar, dividir entre 11, tomar el resto (si es 10 el dígito es 0) y comparar con el último dígito. Se hace dentro de `Container.of()` con una excepción específica y tests con contenedores reales válidos e inválidos.
- **Dónde se ve:** `Container`, `ContainerTest`.

### D-06 Atomicidad en el adaptador y concurrencia con actualizaciones condicionales

- **Tema:** patrón
- **Contexto:** Instalar y retirar cambian tres cosas (precinto, instalación, evento) y la terminal reintenta hasta 3 veces en 5 s.
- **Alternativas consideradas:** `@Transactional` en el caso de uso (prohibido por las reglas); `@Version` en la entidad (el dominio no transporta la versión); una actualización condicional en base de datos.
- **Decisión:** Métodos `register*` del gateway, con `@Transactional` en el adaptador JPA. El cambio de estado del precinto es `UPDATE ... WHERE estado = esperado`; si no actualiza filas se lanza `ConcurrentUpdateGatewayException`. La novedad actualiza sin condición para no perderse.
- **Por qué:** Respeta las reglas, no agrega estado al dominio y solo una de dos instalaciones simultáneas del mismo precinto gana.
- **Consecuencias y trade-offs:** El adaptador conoce las transiciones esperadas. El perdedor recibe 409.
- **Dónde se ve:** `InstallationRepositoryAdapter`, `SealJpaRepository`, `InstallSealUseCase`, `WithdrawSealUseCase`.

### D-07 Trazabilidad paginada, limitada al viaje vigente, sin conteo total

- **Tema:** rendimiento
- **Contexto:** El incidente del 3 de noviembre lo causó este endpoint sin paginar.
- **Alternativas consideradas:** Paginación con `count(*)` y total; cursor; `Slice` con bandera `hasMore`.
- **Decisión:** Parámetros `page` (desde 0), `size` (50 por defecto, máximo 200), y `desde`+`hasta` juntos para pedir historia. Sin rango, solo el viaje vigente. Respuesta con el cuerpo exacto del contrato; la paginación va en cabeceras `X-Page`, `X-Page-Size`, `X-Has-More`.
- **Por qué:** `Slice` no ejecuta `count(*)` sobre cientos de miles de filas y el cuerpo no cambia ("no agregues ni quites campos").
- **Consecuencias y trade-offs:** No hay total de páginas. Un cliente que quiera todo el historial debe iterar páginas.
- **Dónde se ve:** `GetTraceabilityUseCase`, `PageSpec`, `ContainerController`, `CustodyEventRepositoryAdapter`, [perf/README.md](perf/README.md).

### D-08 PRECA: worker en memoria, GET antes de POST, backoff y circuit breaker propios

- **Tema:** patrón
- **Contexto:** PRECA no tiene llave de idempotencia y un POST repetido genera un aviso duplicado sancionable. `POST /instalaciones` no puede esperar a PRECA.
- **Alternativas consideradas:** `@Async` por instalación; Resilience4j; Kafka/RabbitMQ (descartado por el enunciado); un worker programado que lee los avisos `PENDIENTE` de la base.
- **Decisión:** `PrecaNoticeWorker` (`@Scheduled`) toma los `PENDIENTE` y llama a `SendPrecaNoticeUseCase`, que siempre hace GET y solo hace POST si no hay radicado. Backoff exponencial 2 s → 60 s, límite duro de 5 intentos por aviso, circuit breaker (5 fallos seguidos abren 30 s). El 400 no se reintenta. Token OAuth2 client-credentials con caché y timeouts de 2 s y 3 s.
- **Por qué:** Es simple, sobrevive a reinicios porque la fuente de verdad es el estado `PENDIENTE` en la base, y no agrega dependencias.
- **Consecuencias y trade-offs:** Los contadores de intentos están en memoria (R8). Con varias instancias hay una carrera entre GET y POST (R2b). Hay un retraso de hasta 5 s entre la instalación y el aviso.
- **Dónde se ve:** `PrecaNoticeWorker`, `SendPrecaNoticeUseCase`, `PrecaHttpAdapter`, `PrecaHttpAdapterContractTest`, `PrecaNoticeWorkerTest`.

### D-09 Reintentos de la terminal en el retiro no crean novedades falsas

- **Tema:** diseño
- **Contexto:** La terminal reintenta hasta 3 veces en 5 s. Un retiro ya grabado, si se repite, no encontraría instalación activa y generaría una novedad falsa.
- **Alternativas consideradas:** No hacer nada; una llave de idempotencia (no existe en el contrato); deduplicar por contenedor, `serial_leido` y `fecha_hora`.
- **Decisión:** Si ya existe un RETIRO o NOVEDAD con esos tres datos, se devuelve el mismo evento.
- **Por qué:** Evita una novedad falsa sin cambiar el contrato.
- **Consecuencias y trade-offs:** No cubre un reintento con otra `fecha_hora` (R3b). En la instalación no se hizo lo mismo porque el contrato dice 409 para un precinto no disponible.
- **Dónde se ve:** `WithdrawSealUseCase`, `CustodyEventRepositoryGateway.findWithdrawalEvent`.

### D-10 Datos del conductor

- **Tema:** seguridad
- **Contexto:** Cédula, nombre y celular solo se usan para el aviso a PRECA y nunca deben estar en logs.
- **Alternativas consideradas:** Guardar solo hash (imposible, PRECA necesita la cédula); guardarlos y controlar el acceso.
- **Decisión:** Los datos se guardan en la instalación, solo la cédula viaja a PRECA, `Driver.toString()` y los mensajes de error no incluyen valores, el manejador de errores no repite lo recibido y ninguna respuesta incluye datos del conductor; la cédula se muestra enmascarada.
- **Por qué:** Mínimo acceso y ninguna fuga por los caminos que el código controla.
- **Consecuencias y trade-offs:** En H2 las columnas no están cifradas y la API no tiene autenticación (R6b).
- **Dónde se ve:** `Driver`, `RestExceptionHandler`, `PrecaHttpAdapter`, tests `DriverTest`, `ApiIntegrationTest.invalidDataReturns422AndNeverEchoesTheCedula`.

### D-11 Medición con perfil `perf` y endpoint legacy solo para pruebas

- **Tema:** pruebas
- **Contexto:** Hay que medir antes y después de paginar y el servicio nuevo nunca tuvo la versión sin paginar.
- **Alternativas consideradas:** Medir solo la versión nueva; un commit viejo; un endpoint que reproduce el comportamiento anterior.
- **Decisión:** Con `--spring.profiles.active=perf` se cargan los 412.880 eventos del incidente y se expone `/perf/legacy/...`, que carga todo en memoria. En un arranque normal no existe. El intervalo entre solicitudes se comprimió de 30 s a 1 s.
- **Por qué:** Reproduce el problema de memoria con la misma cantidad de filas y en minutos.
- **Consecuencias y trade-offs:** Hay código de prueba en el árbol principal, protegido por el perfil. Los números no son comparables 1 a 1 con producción.
- **Dónde se ve:** `infrastructure/perf`, `perf/run.sh`, [perf/README.md](perf/README.md).

### D-12 Mensajes de error y nombres de campo en español para el cliente de la API

- **Tema:** otro
- **Contexto:** El enunciado no pedía esto. Se hizo después, por UX: operarios y auditores hablan español.
- **Alternativas consideradas:** Dejar los mensajes en inglés; montar i18n completo (`messages.properties`, `MessageSource`); strings en español escritos directamente en el código.
- **Decisión:** Los mensajes de las excepciones de dominio y de gateway, los textos genéricos de `RestExceptionHandler` y los nombres de campo en los errores 422 de validación están en español. Los nombres de campo salen de un mapa Java → contrato (`container` → `contenedor`, `driver` → `conductor`, ...) y los textos de las restricciones de Jakarta (`NotBlank`, `NotNull`, `Pattern`) se traducen por su código. Los identificadores (clases, métodos, variables, códigos de error como `INVALID_DATA`) y los logs siguen en inglés, por la convención ya documentada en `.kiro/steering/architecture.md`.
- **Por qué:** Es lo más simple que cumple el objetivo: no hay tiempo ni necesidad de i18n para un solo idioma.
- **Consecuencias y trade-offs:** No se puede cambiar de idioma sin tocar código. El campo `detalle` de los eventos se tradujo después (D-13). Se fijó `options.encoding = 'UTF-8'` en `build.gradle` para que las tildes compilen igual en Windows y Linux.
- **Dónde se ve:** `RestExceptionHandler`, clases `*Exception`, `build.gradle`, `ApiIntegrationTest`.

### D-13 Texto del campo `detalle` de los eventos de custodia en español

- **Tema:** otro
- **Contexto:** Continuación de D-12. El `detalle` lo arman los casos de uso y los auditores lo ven en la trazabilidad, así que también es texto de cara al cliente. Tampoco lo pedía el enunciado.
- **Alternativas consideradas:** Dejarlo en inglés; guardar un código de detalle y traducirlo al responder; texto en español escrito directamente al crear el evento.
- **Decisión:** Texto en español, con el mismo nivel de detalle y sin datos del conductor. Instalación: `Precinto instalado con la declaración DEX-...`. Retiro limpio: `Precinto retirado en estado INTACTO, operario OP-9`. Novedad: `Novedad: serial leído X, estado físico DANADO, precinto instalado Y (o ninguno), operario OP-9`. Aviso: `Aviso a PRECA radicado con el número R-...`. La semilla usa `Instalación de semilla con la declaración ...`.
- **Por qué:** Es lo más simple y mantiene el criterio de D-12.
- **Consecuencias y trade-offs:** El texto se guarda ya traducido: los eventos que se graben hoy conservarán este idioma aunque el texto cambie después. El estado físico y el serial leído siguen en el texto y no en columnas propias (D-04). Los datos de prueba del perfil `perf` no se tradujeron porque no llegan a producción.
- **Dónde se ve:** `InstallSealUseCase`, `WithdrawSealUseCase`, `SendPrecaNoticeUseCase`, `SeedDataLoader`, y los tests que comparan el texto exacto.

## Lo que dejé fuera y por qué

- Dígito de control ISO 6346 (D-05).
- Endpoint de posición (no está en el contrato). El tipo `POSICION` existe en el modelo de eventos.
- Autenticación de la API propia (S-12, R6b).
- Servidor falso de PRECA para pruebas manuales: el contrato se prueba con WireMock. Sin PRECA local los avisos quedan `PENDIENTE` y el worker los reintenta con backoff.
- Respuesta idempotente de `POST /instalaciones` ante reintentos de la terminal (R3b): el contrato define 409.
- Límite de tasa por consumidor, métricas y alertas (R1b).
- PostgreSQL, migraciones y cifrado de datos en reposo.
- Persistencia de los contadores de intentos del worker (R8).

## Si tuviera más tiempo

- Validar el dígito ISO 6346 en `Container.of()`.
- Llave de idempotencia de la terminal en instalación y retiro.
- PostgreSQL con Flyway, y bloqueo por instalación para ejecutar el worker en varias instancias.
- Límite de tasa y `statement timeout` para consumidores externos; métricas de conexiones en espera y de avisos `PENDIENTE` antiguos.
- Autenticación OAuth2 en la API y cifrado de las columnas del conductor.
- Estado físico del retiro como columna estructurada del evento.
- Tests de integración con WireMock y la aplicación completa (instalar → aviso → radicado).
