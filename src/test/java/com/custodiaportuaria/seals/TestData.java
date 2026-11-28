package com.custodiaportuaria.seals;

import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.PrecaNoticeStatus;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.installation.vob.Driver;
import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;

import java.time.Instant;

/** Fixtures built from the seed CSV rows. */
public final class TestData {

    public static final Instant NOW = Instant.parse("2026-11-19T12:00:00Z");

    private TestData() {
    }

    public static Seal seal(String serial, SealStatus status) {
        Serial s = Serial.of(serial);
        return Seal.initLoaded(s, s.type(), status);
    }

    public static Driver driver() {
        return Driver.of("1032457781", "Jhon Fredy Ospina", "3001234567");
    }

    /** New (PENDIENTE) installation for the given seal/container/declaration. */
    public static Installation newInstallation(String serial, String container, String declaration) {
        return Installation.initNew(Serial.of(serial), Container.of(container), Declaration.of(declaration), "BUN",
                Instant.parse("2026-11-17T11:12:40Z"), "OP-1", "SXK482", driver());
    }

    /** Active installation already loaded from persistence (seed-like). */
    public static Installation activeInstallation(String serial, String container, String declaration) {
        return Installation.initLoaded("inst-" + serial, Serial.of(serial), Container.of(container),
                Declaration.of(declaration), "BUN", Instant.parse("2026-11-17T11:12:40Z"), "OP-1", "SXK482", driver(),
                PrecaNoticeStatus.PENDIENTE, null, null);
    }
}
