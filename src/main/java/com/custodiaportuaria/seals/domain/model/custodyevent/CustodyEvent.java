package com.custodiaportuaria.seals.domain.model.custodyevent;

import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Custody event. Append-only: immutable, no setters and no mutating methods.
 *
 * <p>installedSeal is the seal that really was installed in the container (optional: a novelty can
 * happen with no active installation). reportedSerial is the raw text reported by the operator and is
 * deliberately NOT parsed with Serial.of(): a novelty must be recorded exactly as reported, even if
 * the serial is malformed.
 */
public class CustodyEvent {

    private final String eventId;
    private final CustodyEventType type;
    private final Serial installedSeal;
    private final String reportedSerial;
    private final Container container;
    private final Instant occurredAt;
    private final String port;
    private final String detail;

    private CustodyEvent(String eventId, CustodyEventType type, Serial installedSeal, String reportedSerial,
                         Container container, Instant occurredAt, String port, String detail) {
        this.eventId = eventId;
        this.type = type;
        this.installedSeal = installedSeal;
        this.reportedSerial = reportedSerial;
        this.container = container;
        this.occurredAt = occurredAt;
        this.port = port;
        this.detail = detail;
    }

    /** New event: generated id. installedSeal may be null; the detail is free text and may be empty. */
    public static CustodyEvent initNew(CustodyEventType type, Serial installedSeal, String reportedSerial,
                                       Container container, Instant occurredAt, String port, String detail) {
        if (type == null) {
            throw new RequiredFieldException("tipo");
        }
        if (reportedSerial == null || reportedSerial.isBlank()) {
            throw new RequiredFieldException("serial_leido");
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
        return new CustodyEvent(UUID.randomUUID().toString(), type, installedSeal, reportedSerial, container,
                occurredAt, port, detail == null ? "" : detail);
    }

    /** Event rebuilt from persistence. */
    public static CustodyEvent initLoaded(String eventId, CustodyEventType type, Serial installedSeal,
                                          String reportedSerial, Container container, Instant occurredAt,
                                          String port, String detail) {
        return new CustodyEvent(eventId, type, installedSeal, reportedSerial, container, occurredAt, port, detail);
    }

    public String eventId() {
        return eventId;
    }

    public CustodyEventType type() {
        return type;
    }

    public Optional<Serial> installedSeal() {
        return Optional.ofNullable(installedSeal);
    }

    public String reportedSerial() {
        return reportedSerial;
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
