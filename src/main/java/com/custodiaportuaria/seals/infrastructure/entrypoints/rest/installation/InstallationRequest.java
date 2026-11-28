package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.installation;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

/** Body of POST /instalaciones. JSON names are the external contract. */
public record InstallationRequest(
        @NotBlank @JsonProperty("serial") String serial,
        @NotBlank @JsonProperty("contenedor") String container,
        @NotBlank @JsonProperty("declaracion") String declaration,
        @NotBlank @JsonProperty("puerto") String port,
        @NotNull @JsonProperty("fecha_hora") OffsetDateTime dateTime,
        @NotBlank @JsonProperty("operario_id") String operatorId,
        @NotBlank @JsonProperty("placa") String plate,
        @NotNull @Valid @JsonProperty("conductor") DriverRequest driver) {

    public record DriverRequest(
            @NotBlank @JsonProperty("cedula") String cedula,
            @NotBlank @JsonProperty("nombre") String name,
            @NotBlank @JsonProperty("celular") String phone) {
    }
}
