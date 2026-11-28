# Servicio de custodia de precintos — Custodia Portuaria S.A.S.

API REST para instalar y retirar precintos de contenedores, consultar la trazabilidad y avisar a PRECA. Java 21, Spring Boot 3.3, Gradle, H2 en memoria.

## Requisitos

- Un JDK 21 instalado. Gradle lo detecta solo; si no lo encuentra, intenta descargarlo (toolchain). No hace falta instalar Gradle: se incluye el wrapper.
- Para probar con `curl`: `curl` y, opcionalmente, bash (solo para `perf/run.sh`).

## Un solo comando

| Qué | Linux/macOS | Windows (PowerShell) |
|---|---|---|
| Compilar y ejecutar todos los tests | `./gradlew test` | `.\gradlew.bat test` |
| Levantar el servicio en `http://localhost:8080` | `./gradlew bootRun` | `.\gradlew.bat bootRun` |

Al arrancar se cargan los 20 precintos de `src/main/resources/seed/seals.csv`. Sin PRECA local, los avisos de las instalaciones nuevas quedan `PENDIENTE` y el worker los reintenta con backoff (verás avisos `WARN` en el log: es lo esperado).

## Configuración (variables de entorno)

| Variable | Por defecto | Uso |
|---|---|---|
| `PRECA_BASE_URL` | `http://localhost:9090` | Base de la API de PRECA. |
| `PRECA_TOKEN_URL` | `http://localhost:9090/oauth/token` | Endpoint OAuth2 (client-credentials). |
| `PRECA_CLIENT_ID` / `PRECA_CLIENT_SECRET` | `custodia-portuaria` / `change-me` | Credenciales. El secreto nunca va en código. |
| `PRECA_NIT_OPERADOR` | `900000000-0` | `nit_operador` del aviso. |

Para apagar el worker: `--preca.worker.enabled=false`. Más parámetros en `src/main/resources/application.yml`.

## Probar a mano

```bash
# Instalar (precinto PM-0045101 está DISPONIBLE en la semilla) -> 201
curl -s -X POST localhost:8080/instalaciones -H 'Content-Type: application/json' -d '{
  "serial":"PM-0045101","contenedor":"ABCD1000001","declaracion":"DEX-2026-120001","puerto":"BUN",
  "fecha_hora":"2026-11-19T08:00:00-05:00","operario_id":"OP-7","placa":"ABC123",
  "conductor":{"cedula":"1032457781","nombre":"Jhon Fredy Ospina","celular":"3001234567"}}'

# Retiro correcto (PM-0045112 está instalado en TCLU3398540) -> resultado RETIRADO
curl -s -X POST localhost:8080/contenedores/TCLU3398540/retiros -H 'Content-Type: application/json' -d '{
  "serial_leido":"PM-0045112","estado_fisico":"INTACTO","fecha_hora":"2026-11-19T12:00:00-05:00",
  "operario_id":"OP-7","puerto":"ZFP"}'

# Trazabilidad: viaje vigente, 50 por página (cabeceras X-Page, X-Page-Size, X-Has-More)
curl -si 'localhost:8080/contenedores/TGHU4471201/trazabilidad?size=1'

# Historial: exige desde y hasta (sigue paginado, size máximo 200)
curl -s 'localhost:8080/contenedores/SEGU6044176/trazabilidad?desde=2026-11-01T00:00:00Z&hasta=2026-11-30T00:00:00Z'
```

Códigos: `409` precinto no instalable (o contenedor con otra declaración activa), `422` datos inválidos, `503` una dependencia falló. Un retiro cuyo serial no coincide o con estado `DANADO` no es un error: devuelve `200` con `resultado: NOVEDAD`.

## Estructura

```
domain/                  sin Spring ni JPA
  model/<agregado>/ (+ vob/)   entidades y value objects
  usecase/<agregado>/ (+ exceptions/)
  gateway/               puertos de salida (+ GatewayException)
application/config/      composition root (beans de casos de uso, PRECA)
infrastructure/
  entrypoints/rest/      controllers, DTOs, mappers, manejo de errores
  adapter/persistence/   JPA (+ carga de la semilla)
  adapter/preca/         cliente HTTP de PRECA y worker de avisos
  perf/                  solo con el perfil "perf"
```

## Tests

- Dominio y casos de uso: JUnit 5 + Mockito, sin Spring.
- `PrecaHttpAdapterContractTest`: prueba de contrato contra un PRECA simulado con WireMock (forma exacta del payload, `Authorization: Bearer`, 201/400/503/timeout).
- `PrecaNoticeWorkerTest`: backoff, límite de intentos y circuit breaker.
- `ApiIntegrationTest`: los tres endpoints de punta a punta con H2 y la semilla.

## Documentos

[DECISIONES.md](DECISIONES.md) · [INCIDENTE.md](INCIDENTE.md) · [RIESGOS.md](RIESGOS.md) · [GUIA-EXTENSION.md](GUIA-EXTENSION.md) · [perf/README.md](perf/README.md) · reglas de arquitectura en `.kiro/steering/architecture.md`.
