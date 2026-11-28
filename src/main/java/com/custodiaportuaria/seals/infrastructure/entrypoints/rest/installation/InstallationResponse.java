package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.installation;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Body of the 201 of POST /instalaciones. No driver data is ever returned. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InstallationResponse(
        @JsonProperty("instalacion_id") String installationId,
        @JsonProperty("serial") String serial,
        @JsonProperty("contenedor") String container,
        @JsonProperty("estado_precinto") String sealStatus,
        @JsonProperty("aviso_preca") String precaNotice,
        @JsonProperty("radicado") String radicado) {
}
