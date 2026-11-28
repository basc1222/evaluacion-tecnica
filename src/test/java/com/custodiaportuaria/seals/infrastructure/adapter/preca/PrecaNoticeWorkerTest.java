package com.custodiaportuaria.seals.infrastructure.adapter.preca;

import com.custodiaportuaria.seals.TestData;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.PrecaRejectedException;
import com.custodiaportuaria.seals.domain.gateway.PrecaUnavailableException;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.usecase.installation.SendPrecaNoticeUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PrecaNoticeWorkerTest {

    @Mock
    private InstallationRepositoryGateway installationRepository;
    @Mock
    private SendPrecaNoticeUseCase sendPrecaNotice;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-19T12:00:00Z"));

    private Installation first;
    private Installation second;
    private Installation third;

    @BeforeEach
    void setUp() {
        first = TestData.newInstallation("PM-0045101", "TGHU4471201", "DEX-2026-118204");
        second = TestData.newInstallation("PM-0045102", "CAIU2290533", "DEX-2026-117960");
        third = TestData.newInstallation("PM-0045109", "SEGU6044176", "DEX-2026-118402");
    }

    /** maxAttempts 3, backoff 1s doubling up to 8s, circuit opens after `threshold` failures for 30s. */
    private PrecaNoticeWorker worker(int threshold) {
        var settings = new PrecaProperties.Worker(true, 5000, 50, 3, 1000, 8000, threshold, 30000);
        var properties = new PrecaProperties("http://x", "http://x/t", "id", "secret", "nit", 100, 100, settings);
        return new PrecaNoticeWorker(installationRepository, sendPrecaNotice, properties, clock);
    }

    private void pending(Installation... installations) {
        lenient().when(installationRepository.findPendingPrecaNotices(50)).thenReturn(List.of(installations));
    }

    @Test
    void successfulNoticeIsSentOnce() {
        pending(first);
        PrecaNoticeWorker worker = worker(10);

        worker.runOnce();

        verify(sendPrecaNotice, times(1)).execute(first);
    }

    @Test
    void failedNoticeWaitsForTheBackoffAndThenRetries() {
        pending(first);
        doThrow(new PrecaUnavailableException("status 503", null)).when(sendPrecaNotice).execute(first);
        PrecaNoticeWorker worker = worker(10);

        worker.runOnce();
        worker.runOnce();
        verify(sendPrecaNotice, times(1)).execute(first);

        clock.advance(Duration.ofMillis(1001));
        worker.runOnce();
        verify(sendPrecaNotice, times(2)).execute(first);

        clock.advance(Duration.ofMillis(1500));
        worker.runOnce();
        verify(sendPrecaNotice, times(2)).execute(first);
        clock.advance(Duration.ofMillis(600));
        worker.runOnce();
        verify(sendPrecaNotice, times(3)).execute(first);
    }

    @Test
    void afterTheHardLimitOfAttemptsItStopsRetrying() {
        pending(first);
        doThrow(new PrecaUnavailableException("status 503", null)).when(sendPrecaNotice).execute(first);
        PrecaNoticeWorker worker = worker(10);

        for (int i = 0; i < 6; i++) {
            worker.runOnce();
            clock.advance(Duration.ofSeconds(30));
        }

        verify(sendPrecaNotice, times(3)).execute(first);
    }

    @Test
    void rejectedNoticeIsNeverRetried() {
        pending(first);
        doThrow(new PrecaRejectedException(400)).when(sendPrecaNotice).execute(first);
        PrecaNoticeWorker worker = worker(10);

        worker.runOnce();
        clock.advance(Duration.ofMinutes(5));
        worker.runOnce();

        verify(sendPrecaNotice, times(1)).execute(first);
    }

    @Test
    void circuitBreakerOpensAfterConsecutiveFailuresAndClosesAfterTheCooldown() {
        pending(first, second, third);
        doThrow(new PrecaUnavailableException("status 503", null)).when(sendPrecaNotice).execute(any());
        PrecaNoticeWorker worker = worker(2);

        worker.runOnce();
        verify(sendPrecaNotice, times(1)).execute(first);
        verify(sendPrecaNotice, times(1)).execute(second);
        verify(sendPrecaNotice, never()).execute(third);

        clock.advance(Duration.ofSeconds(10));
        worker.runOnce();
        verify(sendPrecaNotice, never()).execute(third);
        verify(sendPrecaNotice, times(1)).execute(first);

        clock.advance(Duration.ofSeconds(21));
        worker.runOnce();
        verify(sendPrecaNotice, times(2)).execute(first);
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
