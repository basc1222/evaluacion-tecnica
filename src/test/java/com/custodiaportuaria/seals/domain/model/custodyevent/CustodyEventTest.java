package com.custodiaportuaria.seals.domain.model.custodyevent;

import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustodyEventTest {

    private static final Serial SEAL = Serial.of("PM-0045103");
    private static final Container CONTAINER = Container.of("TGHU4471201");
    private static final Instant AT = Instant.parse("2026-11-17T11:12:40Z");

    private static CustodyEvent event(CustodyEventType type, Serial installed, String reported, Container container,
                                      Instant at, String port, String detail) {
        return CustodyEvent.initNew(type, installed, reported, container, at, port, detail);
    }

    @Test
    void initNewGeneratesIdAndKeepsData() {
        CustodyEvent first = event(CustodyEventType.INSTALACION, SEAL, "PM-0045103", CONTAINER, AT, "BUN", "installed");
        CustodyEvent second = event(CustodyEventType.INSTALACION, SEAL, "PM-0045103", CONTAINER, AT, "BUN", "installed");

        assertEquals(CustodyEventType.INSTALACION, first.type());
        assertEquals(SEAL, first.installedSeal().orElseThrow());
        assertEquals("PM-0045103", first.reportedSerial());
        assertEquals(CONTAINER, first.container());
        assertEquals(AT, first.occurredAt());
        assertEquals("BUN", first.port());
        assertEquals("installed", first.detail());
        assertNotEquals(first.eventId(), second.eventId());
    }

    @Test
    void reportedSerialIsKeptRawEvenIfMalformedAndInstalledSealMayBeAbsent() {
        CustodyEvent event = event(CustodyEventType.NOVEDAD, null, "garbled-123", CONTAINER, AT, "BUN", "d");

        assertEquals("garbled-123", event.reportedSerial());
        assertTrue(event.installedSeal().isEmpty());
    }

    @Test
    void nullDetailBecomesEmpty() {
        assertEquals("", event(CustodyEventType.RETIRO, SEAL, "PM-0045103", CONTAINER, AT, "BUN", null).detail());
    }

    @Test
    void initLoadedKeepsStoredId() {
        CustodyEvent event = CustodyEvent.initLoaded("evt-1", CustodyEventType.NOVEDAD, SEAL, "PM-0045103", CONTAINER,
                AT, "BUN", "d");

        assertEquals("evt-1", event.eventId());
    }

    @Test
    void missingRequiredFieldsAreRejected() {
        assertRequired("tipo", () -> event(null, SEAL, "PM-0045103", CONTAINER, AT, "BUN", "d"));
        assertRequired("serial_leido", () -> event(CustodyEventType.RETIRO, SEAL, " ", CONTAINER, AT, "BUN", "d"));
        assertRequired("serial_leido", () -> event(CustodyEventType.RETIRO, SEAL, null, CONTAINER, AT, "BUN", "d"));
        assertRequired("contenedor", () -> event(CustodyEventType.RETIRO, SEAL, "PM-0045103", null, AT, "BUN", "d"));
        assertRequired("fecha_hora", () -> event(CustodyEventType.RETIRO, SEAL, "PM-0045103", CONTAINER, null, "BUN", "d"));
        assertRequired("puerto", () -> event(CustodyEventType.RETIRO, SEAL, "PM-0045103", CONTAINER, AT, " ", "d"));
    }

    private static void assertRequired(String field, Runnable action) {
        RequiredFieldException ex = assertThrows(RequiredFieldException.class, action::run);
        assertEquals("Required field is missing or blank: " + field, ex.getMessage());
    }
}
