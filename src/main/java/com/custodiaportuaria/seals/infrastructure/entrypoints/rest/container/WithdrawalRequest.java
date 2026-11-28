package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.container;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.OffsetDateTime;

/**
 * Body of POST /contenedores/{numero}/retiros. Only empty fields or an estado_fisico outside
 * INTACTO/DANADO are rejected: the CONTENT of serial_leido never produces a 422 (it becomes a novelty).
 */
public record WithdrawalRequest(
        @NotBlank @JsonProperty("serial_leido") String readSerial,
        @NotBlank @Pattern(regexp = "INTACTO|DANADO") @JsonProperty("estado_fisico") String physicalState,
        @NotNull @JsonProperty("fecha_hora") OffsetDateTime dateTime,
        @NotBlank @JsonProperty("operario_id") String operatorId,
        @NotBlank @JsonProperty("puerto") String port) {
}
