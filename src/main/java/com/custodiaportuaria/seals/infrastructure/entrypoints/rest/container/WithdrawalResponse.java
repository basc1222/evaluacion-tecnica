package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.container;

import com.fasterxml.jackson.annotation.JsonProperty;

public record WithdrawalResponse(
        @JsonProperty("contenedor") String container,
        @JsonProperty("serial_leido") String readSerial,
        @JsonProperty("resultado") String result,
        @JsonProperty("evento_id") String eventId) {
}
