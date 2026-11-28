package com.custodiaportuaria.seals.domain.model.custodyevent;

import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;

import java.time.Instant;
import java.util.UUID;

/**
 * Custody event. Append-only: immutable, no setters and no mutating methods. Position events
 * (every 5 min, electronic seals only) are out of scope but would be a separate type in this model.
 */
public class CustodyEvent {

    private final String eventId;
    private final CustodyEventType type;
    private final Serial serial;
    private final Container container;
    private final Instant occurredAt;
    private final String port;
    private final String detail;

    private CustodyEvent(String eventId, CustodyEventType type, Serial serial, Container container,
                         Instant occurredAt, String port, String detail) {
        this.eventId = eventId;
        this.type = type;
        this.serial = serial;
        this.container = container;
        this.occurredAt = occurredAt;
        this.port = port;
        this.detail = detail;
    }

    /** New event: generated id. The detail is free text and may be empty. */
    public static CustodyEvent initNew(CustodyEventType type, Serial serial, Container container,
                                       Instant occurredAt, String port, String detail) {
        if (type == null) {
            throw new RequiredFieldException("tipo");
        }
        if (serial == null) {
            throw new RequiredFieldException("serial");
        }
        if (container == null) {
            throw new RequiredFieldException("contenedor");
        }
        if (occurredAt == null) {
            throw new RequiredFieldException("fecha_hora");
        }
        if (port == null || port.isBlank()) {
            throw new RequiredFieldException("puerto");
        }
        return new CustodyEvent(UUID.randomUUID().toString(), type, serial, container, occurredAt, port,
                detail == null ? "" : detail);
    }

    /** Event rebuilt from persistence. */
    public static CustodyEvent initLoaded(String eventId, CustodyEventType type, Serial serial, Container container,
                                          Instant occurredAt, String port, String detail) {
        return new CustodyEvent(eventId, type, serial, container, occurredAt, port, detail);
    }

    public String eventId() {
        return eventId;
    }

    public CustodyEventType type() {
        return type;
    }

    public Serial serial() {
        return serial;
    }

    public Container container() {
        return container;
    }

    public Instant occurredAt() {
        return occurredAt;
    }

    public String port() {
        return port;
    }

    public String detail() {
        return detail;
    }
}
