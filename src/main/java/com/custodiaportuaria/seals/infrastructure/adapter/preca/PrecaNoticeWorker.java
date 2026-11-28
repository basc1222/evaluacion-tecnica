package com.custodiaportuaria.seals.infrastructure.adapter.preca;

import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.PrecaRejectedException;
import com.custodiaportuaria.seals.domain.gateway.PrecaUnavailableException;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.usecase.installation.SendPrecaNoticeUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Background worker (in memory, single instance) that files PENDIENTE notices in PRECA, so that
 * POST /instalaciones never waits for PRECA. Resilience:
 * - exponential backoff per installation, hard limit of attempts (then it stops and logs an error);
 * - a circuit breaker: after N consecutive failures it stops calling PRECA for a cool-down period;
 * - 400 from PRECA is not retried.
 * Every attempt goes through SendPrecaNoticeUseCase, which always queries PRECA (GET) before posting.
 * Logs contain only installation id and serial; never driver data.
 */
@Component
@ConditionalOnProperty(name = "preca.worker.enabled", havingValue = "true", matchIfMissing = true)
public class PrecaNoticeWorker {

    private static final Logger log = LoggerFactory.getLogger(PrecaNoticeWorker.class);

    private final InstallationRepositoryGateway installationRepository;
    private final SendPrecaNoticeUseCase sendPrecaNotice;
    private final PrecaProperties.Worker settings;
    private final Clock clock;

    private final Map<String, Attempts> attempts = new HashMap<>();
    private int consecutiveFailures;
    private Instant circuitOpenUntil = Instant.MIN;

    public PrecaNoticeWorker(InstallationRepositoryGateway installationRepository,
                             SendPrecaNoticeUseCase sendPrecaNotice, PrecaProperties properties, Clock clock) {
        this.installationRepository = installationRepository;
        this.sendPrecaNotice = sendPrecaNotice;
        this.settings = properties.worker();
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${preca.worker.interval-ms:5000}")
    public void tick() {
        runOnce();
    }

    void runOnce() {
        if (clock.instant().isBefore(circuitOpenUntil)) {
            return;
        }
        for (Installation installation : installationRepository.findPendingPrecaNotices(settings.batchSize())) {
            if (!attempt(installation)) {
                return;
            }
        }
    }

    /** Returns false when the circuit opened and the rest of the batch must be skipped. */
    private boolean attempt(Installation installation) {
        try {
            Attempts state = attempts.computeIfAbsent(installation.installationId(), id -> new Attempts());
            if (state.abandoned || clock.instant().isBefore(state.nextAttemptAt)) {
                return true;
            }
            sendPrecaNotice.execute(installation);
            attempts.remove(installation.installationId());
            consecutiveFailures = 0;
            return true;
        } catch (PrecaUnavailableException e) {
            return recordFailure(installation, e.getMessage());
        } catch (PrecaRejectedException e) {
            attempts.get(installation.installationId()).abandoned = true;
            log.error("PRECA rejected the notice of installation {} (serial {}): {}. Not retried, needs manual review",
                    installation.installationId(), installation.serial(), e.getMessage());
            return true;
        }
    }

    private boolean recordFailure(Installation installation, String reason) {
        Instant now = clock.instant();
        Attempts state = attempts.get(installation.installationId());
        state.count++;
        if (state.count >= settings.maxAttempts()) {
            state.abandoned = true;
            log.error("PRECA notice of installation {} (serial {}) gave up after {} attempts ({}). It stays PENDIENTE "
                            + "and needs manual follow-up", installation.installationId(), installation.serial(),
                    state.count, reason);
        } else {
            long backoffMs = Math.min(settings.maxBackoffMs(), settings.initialBackoffMs() << (state.count - 1));
            state.nextAttemptAt = now.plus(Duration.ofMillis(backoffMs));
            log.warn("PRECA notice of installation {} failed ({}), attempt {}/{}, next try in {} ms",
                    installation.installationId(), reason, state.count, settings.maxAttempts(), backoffMs);
        }
        consecutiveFailures++;
        if (consecutiveFailures >= settings.circuitFailureThreshold()) {
            circuitOpenUntil = now.plus(Duration.ofMillis(settings.circuitOpenMs()));
            consecutiveFailures = 0;
            log.warn("PRECA circuit breaker OPEN for {} ms", settings.circuitOpenMs());
            return false;
        }
        return true;
    }

    private static final class Attempts {
        private int count;
        private boolean abandoned;
        private Instant nextAttemptAt = Instant.MIN;
    }
}
