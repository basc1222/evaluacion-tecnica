package com.custodiaportuaria.seals.infrastructure.entrypoints.rest;

import com.custodiaportuaria.seals.domain.gateway.GatewayException;
import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;
import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.ContainerDeclarationConflictException;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotInstallableException;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;
import java.util.Map;

/**
 * Maps failures to the contract: 409 (seal/declaration cannot be used), 422 (invalid data), 503 (an
 * outbound dependency failed). Client-facing texts are in Spanish (hardcoded on purpose, no i18n
 * framework); identifiers and logs stay in English. Messages never echo request values: the body can
 * contain the driver cedula and nothing from the request is logged.
 */
@RestControllerAdvice
public class RestExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

    /** Java field name of the request DTOs -> field name of the Spanish API contract. */
    private static final Map<String, String> FIELD_NAMES = Map.ofEntries(
            Map.entry("serial", "serial"),
            Map.entry("container", "contenedor"),
            Map.entry("declaration", "declaracion"),
            Map.entry("port", "puerto"),
            Map.entry("dateTime", "fecha_hora"),
            Map.entry("operatorId", "operario_id"),
            Map.entry("plate", "placa"),
            Map.entry("driver", "conductor"),
            Map.entry("cedula", "cedula"),
            Map.entry("name", "nombre"),
            Map.entry("phone", "celular"),
            Map.entry("readSerial", "serial_leido"),
            Map.entry("physicalState", "estado_fisico"));

    @ExceptionHandler({SealNotInstallableException.class, ContainerDeclarationConflictException.class})
    public ResponseEntity<ErrorResponse> conflict(DomainException e) {
        return respond(HttpStatus.CONFLICT, "CONFLICT", e.getMessage(), null);
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ErrorResponse> invalidData(DomainException e) {
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_DATA", e.getMessage(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> invalidBody(MethodArgumentNotValidException e) {
        List<String> details = e.getBindingResult().getFieldErrors().stream()
                .map(f -> contractPath(f.getField()) + ": " + spanishMessage(f))
                .toList();
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_DATA", "La validación de la solicitud falló", details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> unreadable(HttpMessageNotReadableException e) {
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_DATA",
                "El cuerpo de la solicitud falta o tiene un formato incorrecto", null);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorResponse> invalidParameter(Exception e) {
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_DATA",
                "Un parámetro de la solicitud es inválido o falta", null);
    }

    @ExceptionHandler(GatewayException.class)
    public ResponseEntity<ErrorResponse> gatewayFailure(GatewayException e) {
        log.error("Outbound dependency failed: {}", e.getMessage(), e.getCause());
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE", "Servicio no disponible temporalmente", null);
    }

    private static ResponseEntity<ErrorResponse> respond(HttpStatus status, String error, String message,
                                                         List<String> details) {
        return ResponseEntity.status(status).body(new ErrorResponse(error, message, details));
    }

    /** driver.cedula -> conductor.cedula. Unknown segments are kept as they are. */
    private static String contractPath(String javaPath) {
        StringBuilder result = new StringBuilder();
        for (String segment : javaPath.split("\\.")) {
            result.append(result.isEmpty() ? "" : ".").append(FIELD_NAMES.getOrDefault(segment, segment));
        }
        return result.toString();
    }

    /** Spanish text per Jakarta constraint; never includes the rejected value. */
    private static String spanishMessage(FieldError error) {
        String code = error.getCode() == null ? "" : error.getCode();
        return switch (code) {
            case "NotBlank" -> "no debe estar vacío";
            case "NotNull" -> "no debe ser nulo";
            case "Pattern" -> "tiene un formato inválido";
            default -> "valor inválido";
        };
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ErrorResponse(String error, String message, List<String> details) {
    }
}
