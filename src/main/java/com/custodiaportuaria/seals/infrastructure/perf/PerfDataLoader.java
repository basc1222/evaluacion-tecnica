package com.custodiaportuaria.seals.infrastructure.perf;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Only for the "perf" profile. Reproduces the container of the November 3 incident: MSKU7730412 with
 * 1,212 custody events and 411,668 position events since 2021-08-14 (numbers taken from INCIDENTE.md).
 */
@Component
@Profile("perf")
@Order(2)
public class PerfDataLoader implements CommandLineRunner {

    static final String CONTAINER = "MSKU7730412";
    private static final int CUSTODY_EVENTS = 1212;
    private static final int POSITION_EVENTS = 411668;
    private static final String[] CUSTODY_TYPES = {"INSTALACION", "AVISO_RADICADO", "RETIRO", "NOVEDAD"};
    private static final Logger log = LoggerFactory.getLogger(PerfDataLoader.class);

    private final JdbcTemplate jdbc;

    public PerfDataLoader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        Instant start = Instant.parse("2021-08-14T00:00:00Z");
        Instant end = Instant.parse("2026-11-03T00:00:00Z");
        long span = end.getEpochSecond() - start.getEpochSecond();
        List<Object[]> batch = new ArrayList<>();
        int total = CUSTODY_EVENTS + POSITION_EVENTS;
        for (int i = 0; i < total; i++) {
            boolean position = i >= CUSTODY_EVENTS;
            Instant at = start.plusSeconds(span * i / total);
            batch.add(new Object[] {
                    "perf-" + i,
                    position ? "POSICION" : CUSTODY_TYPES[i % CUSTODY_TYPES.length],
                    "PE-0091801",
                    "PE-0091801",
                    CONTAINER,
                    OffsetDateTime.ofInstant(at, ZoneOffset.UTC),
                    "BUN",
                    position ? "lat=10.39,lon=-75.51" : "perf custody event"});
            if (batch.size() == 5000) {
                flush(batch);
            }
        }
        flush(batch);
        log.info("Perf data loaded: {} custody + {} position events for {}", CUSTODY_EVENTS, POSITION_EVENTS,
                CONTAINER);
    }

    private void flush(List<Object[]> batch) {
        jdbc.batchUpdate("insert into custody_event (event_id, type, installed_seal, reported_serial, container, "
                + "occurred_at, port, detail) values (?,?,?,?,?,?,?,?)", batch);
        batch.clear();
    }
}
