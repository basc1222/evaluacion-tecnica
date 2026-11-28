package com.custodiaportuaria.seals.infrastructure.entrypoints.rest;

import com.custodiaportuaria.seals.domain.gateway.GatewayException;
import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;
import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.ContainerDeclarationConflictException;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotInstallableException;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Maps failures to the contract: 409 (seal/declaration cannot be used), 422 (invalid data), 503 (an
 * outbound dependency failed). Messages never echo request values: the body can contain the driver cedula
 * and nothing from the request is logged.
 */
@RestControllerAdvice
public class RestExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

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
        Class<?> target = e.getBindingResult().getTarget() == null ? null : e.getBindingResult().getTarget().getClass();
        List<String> details = e.getBindingResult().getFieldErrors().stream()
                .map(f -> jsonPath(target, f.getField()) + ": " + f.getDefaultMessage())
                .toList();
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_DATA", "Request validation failed", details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> unreadable(HttpMessageNotReadableException e) {
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_DATA", "Request body is missing or malformed", null);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorResponse> invalidParameter(Exception e) {
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_DATA", "Invalid or missing request parameter", null);
    }

    @ExceptionHandler(GatewayException.class)
    public ResponseEntity<ErrorResponse> gatewayFailure(GatewayException e) {
        log.error("Outbound dependency failed: {}", e.getMessage(), e.getCause());
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE", "Service temporarily unavailable", null);
    }

    private static ResponseEntity<ErrorResponse> respond(HttpStatus status, String error, String message,
                                                         List<String> details) {
        return ResponseEntity.status(status).body(new ErrorResponse(error, message, details));
    }

    /** Translates a Java path (driver.cedula) to the contract path (conductor.cedula). */
    private static String jsonPath(Class<?> root, String path) {
        StringBuilder result = new StringBuilder();
        Class<?> current = root;
        for (String segment : path.split("\\.")) {
            String name = segment;
            Class<?> next = null;
            if (current != null && current.isRecord()) {
                try {
                    Field field = current.getDeclaredField(segment);
                    JsonProperty annotation = field.getAnnotation(JsonProperty.class);
                    name = annotation == null ? segment : annotation.value();
                    next = field.getType();
                } catch (NoSuchFieldException e) {
                    name = segment;
                }
            }
            result.append(result.isEmpty() ? "" : ".").append(name);
            current = next;
        }
        return result.toString();
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ErrorResponse(String error, String message, List<String> details) {
    }
}
