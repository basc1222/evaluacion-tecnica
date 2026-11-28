# Guía de extensión: agregar `POST /precintos/{serial}/anular`

Objetivo: anular un precinto que está `DISPONIBLE`. Un precinto en cualquier otro estado no se puede anular. Esta guía explica qué tocar y en qué orden, siguiendo los mismos patrones del resto del proyecto. No está implementado.

Antes de empezar lee `.kiro/steering/architecture.md`. Reglas que más se rompen: el dominio no lleva anotaciones de Spring, los casos de uso no llevan `@Transactional`, todo el código y los mensajes van en inglés y los value objects nunca son `record`.

## Qué decide el contrato (confirma con quien pidió la funcionalidad)

| Pregunta | Propuesta | Por qué |
|---|---|---|
| Respuesta exitosa | `200 { "serial": "...", "estado_precinto": "ANULADO" }` | Mismo estilo que los demás endpoints (nombres del contrato en español en el JSON, en inglés en el código). |
| Precinto que no existe | `404` | Hoy `SealNotFoundException` ya existe y el manejador de errores todavía no la mapea. |
| Precinto que no está `DISPONIBLE` | `409` | Igual que "no se puede instalar": el estado actual no permite la operación. |
| Serial con formato inválido | `422` | Lo da `Serial.of()` con `InvalidSerialException`. |
| ¿Se registra un `EventoCustodia`? | No | Los tipos de evento del contrato son 4 (`INSTALACION`, `AVISO_RADICADO`, `RETIRO`, `NOVEDAD`) y ninguno es una anulación. Agregar uno cambia el contrato de trazabilidad. |

## Pasos, en este orden

### 1. Estado y regla en el dominio (sin Spring)

- **Estado:** `ANULADO` ya existe en `SealStatus`. No se agrega nada. Se agrega un método con la misma forma que `canBeInstalled()`:

  ```java
  // domain/model/seal/SealStatus.java
  public boolean canBeAnnulled() {
      return this == DISPONIBLE;
  }
  ```

- **Entidad `Seal`:** se agrega la transición, igual que `install()`:

  ```java
  // domain/model/seal/Seal.java
  public void annul() {
      if (!status.canBeAnnulled()) {
          throw new SealNotAnnulableException(serial.value());
      }
      this.status = SealStatus.ANULADO;
  }
  ```

- **Value objects:** no hace falta ninguno nuevo. El serial del path se valida con `Serial.of()`, que ya existe.

### 2. Excepción de dominio

Crear `domain/usecase/seal/exceptions/SealNotAnnulableException.java`. Extiende `DomainException`, recibe solo el serial y arma el mensaje dentro de la clase:

```java
public class SealNotAnnulableException extends DomainException {
    public SealNotAnnulableException(String serial) {
        super("Seal " + serial + " cannot be annulled: it is not DISPONIBLE");
    }
}
```

### 3. Puerto de salida y caso de uso

- **Gateway:** en `SealRepositoryGateway` agregar `void annul(Seal seal)`. Se documenta en el puerto que lanza `ConcurrentUpdateGatewayException` si el precinto cambió desde que se leyó (igual que `registerInstallation`).
- **Caso de uso:** `domain/usecase/seal/AnnulSealUseCase.java`, clase concreta, constructor con `SealRepositoryGateway`. Es el único lugar con la lógica:

  ```java
  public Seal execute(Serial serial) {
      try {
          Seal seal = sealRepository.findBySerial(serial)
                  .orElseThrow(() -> new SealNotFoundException(serial.value()));
          seal.annul();
          sealRepository.annul(seal);
          return seal;
      } catch (ConcurrentUpdateGatewayException e) {
          throw new SealNotAnnulableException(serial.value());
      }
  }
  ```

  Reglas: sin `@Transactional`, sin DTOs, y todo el cuerpo dentro del `try` (ningún código antes o después del bloque en ese método).

### 4. Adaptador de persistencia

En `infrastructure/adapter/persistence/seal/SealRepositoryAdapter.java` implementar `annul`. Es una sola actualización, así que usa el compare-and-set que ya existe en `SealJpaRepository` (`updateStatusIfCurrent(serial, ANULADO, DISPONIBLE)`). Si actualiza 0 filas, lanza `ConcurrentUpdateGatewayException`. Este es el método que lleva `@Transactional` si necesita atomicidad con otras tablas; con una sola actualización no es necesario.

### 5. Composition root

En `application/config/UseCaseConfig.java` agregar el `@Bean` de `AnnulSealUseCase`. No se escribe lógica de negocio ahí.

### 6. Endpoint, DTO y mapper

En `infrastructure/entrypoints/rest/seal/`:

| Clase | Contenido |
|---|---|
| `SealController` | `@PostMapping("/precintos/{serial}/anular")`. Convierte el path con `Serial.of(serial)` ANTES de llamar al caso de uso. |
| `SealResponse` | `record` de respuesta con `@JsonProperty("serial")` y `@JsonProperty("estado_precinto")`. No tiene body de request. |
| `SealRestMapper` | `toResponse(Seal)`. |

En `RestExceptionHandler` agregar dos entradas: `SealNotFoundException` → 404 y `SealNotAnnulableException` → 409 (esta última se suma a la lista de conflictos que ya existe). Sin esto, `DomainException` la convertiría en 422.

### 7. Tests (JUnit 5 + Mockito, sin Spring salvo el de integración)

Usa los casos de la semilla:

| Test | Qué cubre |
|---|---|
| `SealTest` (ampliar) | `PM-0045101` `DISPONIBLE` → `annul()` deja `ANULADO`. Un `@ParameterizedTest` con `INSTALADO` (`PM-0045103`), `RETIRADO` (`PM-0045105`), `CON_NOVEDAD` (`PM-0045106`) y `ANULADO` (`PM-0045107`) lanza `SealNotAnnulableException` y no cambia el estado. |
| `AnnulSealUseCaseTest` (nuevo, Mockito puro) | Camino feliz y llamada a `annul` del gateway. Precinto inexistente → `SealNotFoundException` y nunca se llama al gateway. Precinto no disponible → `SealNotAnnulableException`. `ConcurrentUpdateGatewayException` del gateway → `SealNotAnnulableException`. |
| `ApiIntegrationTest` (ampliar) | `POST /precintos/PM-0045109/anular` → 200 y `ANULADO`; repetir la llamada → 409; `PM-0045103` → 409; `PM-0049999` → 404; `abc` → 422. Después, `POST /instalaciones` con el precinto anulado → 409. |

### 8. Documentación y commits

- Agregar el endpoint al `README.md` y la decisión de no generar evento a `DECISIONES.md`.
- Commits pequeños, uno por paso: `feat: Seal.annul and SealNotAnnulableException`, `feat: AnnulSealUseCase with tests`, `feat: POST /precintos/{serial}/anular`, `docs: ...`.

## Lista de verificación final

- [ ] `./gradlew test` en verde.
- [ ] El paquete `domain` no importa nada de Spring ni de JPA.
- [ ] La excepción recibe solo el serial y arma el mensaje por dentro.
- [ ] El caso de uso no tiene `@Transactional` ni conoce DTOs.
- [ ] Ningún log ni mensaje de error repite datos sensibles (aquí solo hay seriales).
