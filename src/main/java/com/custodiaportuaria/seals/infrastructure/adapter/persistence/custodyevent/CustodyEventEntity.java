package com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent;

import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "custody_event", indexes = {
        @Index(name = "idx_event_container_date", columnList = "container, occurredAt")
})
public class CustodyEventEntity {

    @Id
    @Column(length = 40)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CustodyEventType type;

    /** Seal that really was installed (may be null). Not a foreign key on purpose: novelties must always insert. */
    @Column(length = 20)
    private String installedSeal;

    /** Raw text reported by the operator. Never parsed. */
    @Column(nullable = false, length = 200)
    private String reportedSerial;

    @Column(nullable = false, length = 11)
    private String container;

    @Column(nullable = false)
    private Instant occurredAt;

    @Column(nullable = false, length = 20)
    private String port;

    @Column(length = 1000)
    private String detail;

    protected CustodyEventEntity() {
    }

    public static CustodyEventEntity from(CustodyEvent event) {
        CustodyEventEntity entity = new CustodyEventEntity();
        entity.eventId = event.eventId();
        entity.type = event.type();
        entity.installedSeal = event.installedSeal().map(Serial::value).orElse(null);
        entity.reportedSerial = event.reportedSerial();
        entity.container = event.container().value();
        entity.occurredAt = event.occurredAt();
        entity.port = event.port();
        entity.detail = event.detail();
        return entity;
    }

    public CustodyEvent toDomain() {
        return CustodyEvent.initLoaded(eventId, type, installedSeal == null ? null : Serial.of(installedSeal),
                reportedSerial, Container.of(container), occurredAt, port, detail);
    }
}
