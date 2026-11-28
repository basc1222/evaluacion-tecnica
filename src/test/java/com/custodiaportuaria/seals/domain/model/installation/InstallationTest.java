package com.custodiaportuaria.seals.domain.model.installation;

import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.installation.vob.Driver;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstallationTest {

    // Seed row: PM-0045103, TGHU4471201, DEX-2026-118204, BUN, SXK482, Jhon Fredy Ospina
    private static final Serial SERIAL = Serial.of("PM-0045103");
    private static final Container CONTAINER = Container.of("TGHU4471201");
    private static final Declaration DECLARATION = Declaration.of("DEX-2026-118204");
    private static final Instant AT = Instant.parse("2026-11-17T11:12:40Z");
    private static final Driver DRIVER = Driver.of("1032457781", "Jhon Fredy Ospina", "3001234567");

    private static Installation create(Serial serial, Container container, Declaration declaration, String port,
                                       Instant at, String operatorId, String plate, Driver driver) {
        return Installation.initNew(serial, container, declaration, port, at, operatorId, plate, driver);
    }

    @Test
    void initNewStartsPendingWithoutRadicadoAndGeneratesId() {
        Installation first = create(SERIAL, CONTAINER, DECLARATION, "BUN", AT, "OP-1", "SXK482", DRIVER);
        Installation second = create(SERIAL, CONTAINER, DECLARATION, "BUN", AT, "OP-1", "SXK482", DRIVER);

        assertEquals(PrecaNoticeStatus.PENDIENTE, first.precaNotice());
        assertTrue(first.radicado().isEmpty());
        assertEquals(SERIAL, first.serial());
        assertEquals(CONTAINER, first.container());
        assertEquals(DECLARATION, first.declaration());
        assertEquals("BUN", first.port());
        assertEquals(AT, first.installedAt());
        assertNotEquals(first.installationId(), second.installationId());
    }

    @Test
    void initLoadedKeepsStoredStatusAndRadicado() {
        Installation loaded = Installation.initLoaded("id-1", SERIAL, CONTAINER, DECLARATION, "BUN", AT, "OP-1",
                "SXK482", DRIVER, PrecaNoticeStatus.RADICADO, "R-26-0558120");

        assertEquals("id-1", loaded.installationId());
        assertEquals(PrecaNoticeStatus.RADICADO, loaded.precaNotice());
        assertEquals("R-26-0558120", loaded.radicado().orElseThrow());
    }

    @Test
    void missingRequiredFieldsAreRejected() {
        assertRequired("serial", () -> create(null, CONTAINER, DECLARATION, "BUN", AT, "OP-1", "SXK482", DRIVER));
        assertRequired("contenedor", () -> create(SERIAL, null, DECLARATION, "BUN", AT, "OP-1", "SXK482", DRIVER));
        assertRequired("declaracion", () -> create(SERIAL, CONTAINER, null, "BUN", AT, "OP-1", "SXK482", DRIVER));
        assertRequired("puerto", () -> create(SERIAL, CONTAINER, DECLARATION, " ", AT, "OP-1", "SXK482", DRIVER));
        assertRequired("fecha_hora", () -> create(SERIAL, CONTAINER, DECLARATION, "BUN", null, "OP-1", "SXK482", DRIVER));
        assertRequired("operario_id", () -> create(SERIAL, CONTAINER, DECLARATION, "BUN", AT, null, "SXK482", DRIVER));
        assertRequired("placa", () -> create(SERIAL, CONTAINER, DECLARATION, "BUN", AT, "OP-1", "", DRIVER));
        assertRequired("conductor", () -> create(SERIAL, CONTAINER, DECLARATION, "BUN", AT, "OP-1", "SXK482", null));
    }

    private static void assertRequired(String field, Runnable action) {
        RequiredFieldException ex = assertThrows(RequiredFieldException.class, action::run);
        assertEquals("Required field is missing or blank: " + field, ex.getMessage());
    }
}
