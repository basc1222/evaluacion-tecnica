# Reglas de arquitectura (servicio de custodia de precintos)

Stack: Java 21, Spring Boot 3.x, Gradle, H2 en memoria. Paquete base: `com.custodiaportuaria.seals`.

**Todo el código (clases, métodos, variables, mensajes de excepción, tests) se escribe en inglés.** Solo se conservan en español los valores y campos del contrato externo (`DISPONIBLE`, `MECANICO`, `estado_fisico`, etc.).

## Capas (hexagonal)

- `domain/` SIN Spring, SIN JPA, SIN anotaciones de framework.
  - `domain/model/<aggregate>/` entidades de dominio.
  - `domain/model/<aggregate>/vob/` value objects: clases normales con `of()` que validan. NUNCA `record`.
  - `domain/usecase/<aggregate>/` casos de uso: clases concretas, no interfaces.
  - `domain/usecase/<aggregate>/exceptions/` excepciones de dominio. Extienden `DomainException`, reciben solo el parámetro necesario y arman el mensaje DENTRO de la excepción.
  - `domain/gateway/` puertos de salida (`SealRepositoryGateway`, `PrecaGateway`) y `GatewayException` abstracta (con `cause`).
- `application/config/` composition root: ensambla casos de uso con gateways, seguridad, datasource. Sin reglas de negocio.
- `infrastructure/` con Spring:
  - `entrypoints/rest/<aggregate>/` controllers, DTOs request/response y mapper DTO<->dominio.
  - `adapter/persistence/<aggregate>/` adaptador JPA que implementa el gateway de persistencia.
  - `adapter/preca/` adaptador que implementa el gateway hacia PRECA.

## Reglas de código

- Los controllers reciben DTOs validados (Jakarta Validation) y los convierten a dominio (VO `of()` o mapper) ANTES de invocar el caso de uso. El caso de uso nunca ve un DTO.
- Los casos de uso NO llevan `@Transactional`. Va en los métodos del adaptador de persistencia que necesiten atomicidad.
- `try/catch`: nunca código antes ni después del bloque en el mismo método; todo el cuerpo relevante va dentro del `try`.
- Entidades con reglas de construcción distintas usan factories estáticas `initNew` / `initLoaded`, sin constructor público único.
- Tests de dominio/casos de uso: JUnit 5 + Mockito puro, SIN contexto de Spring. Cubrir camino feliz, cada validación y cada excepción de negocio.

## Reglas de negocio críticas

- Una novedad de retiro nunca se pierde ni se descarta: se registra siempre con lo que reportó el operario.
- Eventos de custodia: solo inserción (append-only).
- Datos del conductor (cédula/nombre/celular): nunca en logs; fuera del payload a PRECA la cédula se muestra solo con los últimos 4 dígitos.
- Trazabilidad: siempre paginada y limitada al viaje vigente por defecto; nunca cargar el historial completo en memoria.
- PRECA no deduplica: consultar GET antes de cada POST. La llamada a PRECA es asíncrona y nunca bloquea `POST /instalaciones`.
- No agregar nada que no se pida (YAGNI).
