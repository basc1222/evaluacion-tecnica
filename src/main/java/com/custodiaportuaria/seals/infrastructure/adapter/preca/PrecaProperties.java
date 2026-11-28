package com.custodiaportuaria.seals.infrastructure.adapter.preca;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** PRECA connection and worker settings. The secret comes from the environment, never from code. */
@ConfigurationProperties(prefix = "preca")
public record PrecaProperties(String baseUrl, String tokenUrl, String clientId, String clientSecret,
                              String nitOperador, int connectTimeoutMs, int readTimeoutMs, Worker worker) {

    public record Worker(boolean enabled, long intervalMs, int batchSize, int maxAttempts, long initialBackoffMs,
                         long maxBackoffMs, int circuitFailureThreshold, long circuitOpenMs) {
    }
}
