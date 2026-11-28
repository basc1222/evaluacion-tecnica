package com.custodiaportuaria.seals.domain.model.custodyevent;

import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CustodyEventTest {

    private static final Serial SERIAL = Serial.of("PM-0045103");
    private static final Container CONTAINER = Container.of("TGHU4471201");
    private static final Instant AT = Instant.parse("2026-11-17T11:12:40Z");

    @Test
    void initNewGeneratesIdAndKeepsData() {
        CustodyEvent first = CustodyEvent.initNew(CustodyEventType.INSTALACION, SERIAL, CONTAINER, AT, "BUN", "installed");
        CustodyEvent second = CustodyEvent.initNew(CustodyEventType.INSTALACION, SERIAL, CONTAINER, AT, "BUN", "installed");

        assertEquals(CustodyEventType.INSTALACION, first.type());
        assertEquals(SERIAL, first.serial());
        assertEquals(CONTAINER, first.container());
        assertEquals(AT, first.occurredAt());
        assertEquals("BUN", first.port());
        assertEquals("installed", first.detail());
        assertNotEquals(first.eventId(), second.eventId());
    }

    @Test
    void nullDetailBecomesEmpty() {
        CustodyEvent event = CustodyEvent.initNew(CustodyEventType.RETIRO, SERIAL, CONTAINER, AT, "BUN", null);

        assertEquals("", event.detail());
    }

    @Test
    void initLoadedKeepsStoredId() {
        CustodyEvent event = CustodyEvent.initLoaded("evt-1", CustodyEventType.NOVEDAD, SERIAL, CONTAINER, AT, "BUN", "d");

        assertEquals("evt-1", event.eventId());
    }

    @Test
    void missingRequiredFieldsAreRejected() {
        assertRequired("tipo", () -> CustodyEvent.initNew(null, SERIAL, CONTAINER, AT, "BUN", "d"));
        assertRequired("serial", () -> CustodyEvent.initNew(CustodyEventType.RETIRO, null, CONTAINER, AT, "BUN", "d"));
        assertRequired("contenedor", () -> CustodyEvent.initNew(CustodyEventType.RETIRO, SERIAL, null, AT, "BUN", "d"));
        assertRequired("fecha_hora", () -> CustodyEvent.initNew(CustodyEventType.RETIRO, SERIAL, CONTAINER, null, "BUN", "d"));
        assertRequired("puerto", () -> CustodyEvent.initNew(CustodyEventType.RETIRO, SERIAL, CONTAINER, AT, " ", "d"));
    }

    private static void assertRequired(String field, Runnable action) {
        RequiredFieldException ex = assertThrows(RequiredFieldException.class, action::run);
        assertEquals("Required field is missing or blank: " + field, ex.getMessage());
    }
}
