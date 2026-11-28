package com.custodiaportuaria.seals.infrastructure.adapter.persistence.seed;

import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.PrecaNoticeStatus;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.installation.vob.Driver;
import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import com.custodiaportuaria.seals.domain.model.seal.SealType;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent.CustodyEventEntity;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent.CustodyEventJpaRepository;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.installation.InstallationEntity;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.installation.InstallationJpaRepository;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.seal.SealEntity;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.seal.SealJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Loads the 20 seed rows of seed/seals.csv at startup. Assumptions (see DECISIONES.md):
 * CSV times are America/Bogota; seed installations count as already filed in PRECA (so a restart does
 * not send historical notices); closed installations use their installation time as closing time.
 */
@Component
@ConditionalOnProperty(name = "seed.enabled", havingValue = "true", matchIfMissing = true)
public class SeedDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataLoader.class);
    private static final ZoneId CSV_ZONE = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SealJpaRepository sealJpa;
    private final InstallationJpaRepository installationJpa;
    private final CustodyEventJpaRepository eventJpa;

    public SeedDataLoader(SealJpaRepository sealJpa, InstallationJpaRepository installationJpa,
                          CustodyEventJpaRepository eventJpa) {
        this.sealJpa = sealJpa;
        this.installationJpa = installationJpa;
        this.eventJpa = eventJpa;
    }

    @Override
    @Transactional
    public void run(String... args) throws IOException {
        int rows = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("seed/seals.csv").getInputStream(), StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    load(line.split(",", -1));
                    rows++;
                }
            }
        }
        log.info("Seed data loaded: {} seals", rows);
    }

    private void load(String[] c) {
        Serial serial = Serial.of(c[0]);
        SealStatus status = SealStatus.valueOf(c[2]);
        sealJpa.save(SealEntity.from(Seal.initLoaded(serial, SealType.valueOf(c[1]), status)));
        if (c[3].isBlank()) {
            return;
        }
        Container container = Container.of(c[3]);
        Instant installedAt = LocalDateTime.parse(c[6], CSV_TIME).atZone(CSV_ZONE).toInstant();
        boolean closed = status == SealStatus.RETIRADO || status == SealStatus.CON_NOVEDAD;
        Installation installation = Installation.initLoaded("seed-" + c[0], serial, container,
                Declaration.of(c[4]), c[5], installedAt, "SEED", c[7], Driver.of(c[8], c[9], "0000000000"),
                PrecaNoticeStatus.RADICADO, "SEED-" + c[0], closed ? installedAt : null);
        installationJpa.save(InstallationEntity.from(installation));
        eventJpa.save(CustodyEventEntity.from(CustodyEvent.initNew(CustodyEventType.INSTALACION, serial, c[0],
                container, installedAt, c[5], "Instalación de semilla con la declaración " + c[4])));
    }
}
