package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.container;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Exact contract body. Pagination data travels in headers (X-Page, X-Page-Size, X-Has-More). */
public record TraceabilityResponse(
        @JsonProperty("contenedor") String container,
        @JsonProperty("eventos") List<EventResponse> events) {

    public record EventResponse(
            @JsonProperty("evento_id") String eventId,
            @JsonProperty("tipo") String type,
            @JsonProperty("serial") String serial,
            @JsonProperty("fecha_hora") String dateTime,
            @JsonProperty("puerto") String port,
            @JsonProperty("detalle") String detail) {
    }
}
