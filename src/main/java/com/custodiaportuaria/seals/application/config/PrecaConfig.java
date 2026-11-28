package com.custodiaportuaria.seals.application.config;

import com.custodiaportuaria.seals.domain.gateway.PrecaGateway;
import com.custodiaportuaria.seals.infrastructure.adapter.preca.PrecaHttpAdapter;
import com.custodiaportuaria.seals.infrastructure.adapter.preca.PrecaProperties;
import com.custodiaportuaria.seals.infrastructure.adapter.preca.PrecaRestClients;
import com.custodiaportuaria.seals.infrastructure.adapter.preca.PrecaTokenProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

import java.time.Clock;

/** Wires the PRECA adapter (OAuth2 client-credentials + timeouts) and enables the background worker. */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(PrecaProperties.class)
public class PrecaConfig {

    @Bean
    public PrecaGateway precaGateway(PrecaProperties properties, Clock clock) {
        RestClient client = PrecaRestClients.create(properties.baseUrl(), properties.connectTimeoutMs(),
                properties.readTimeoutMs());
        PrecaTokenProvider tokenProvider = new PrecaTokenProvider(client, properties.tokenUrl(),
                properties.clientId(), properties.clientSecret(), clock);
        return new PrecaHttpAdapter(client, tokenProvider, properties.nitOperador());
    }
}
