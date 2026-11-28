package com.custodiaportuaria.seals.infrastructure.adapter.preca;

import com.custodiaportuaria.seals.domain.gateway.PrecaUnavailableException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;

/** OAuth2 client-credentials token with in-memory cache. The token and the secret are never logged. */
public class PrecaTokenProvider {

    private static final long EXPIRY_MARGIN_SECONDS = 30;

    private final RestClient restClient;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final Clock clock;

    private String token;
    private Instant expiresAt;

    public PrecaTokenProvider(RestClient restClient, String tokenUrl, String clientId, String clientSecret,
                              Clock clock) {
        this.restClient = restClient;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.clock = clock;
    }

    public synchronized String token() {
        if (token == null || clock.instant().isAfter(expiresAt.minusSeconds(EXPIRY_MARGIN_SECONDS))) {
            refresh();
        }
        return token;
    }

    /** Forces a new token on the next call (used after a 401). */
    public synchronized void invalidate() {
        this.token = null;
    }

    private void refresh() {
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            TokenResponse response = restClient.post().uri(tokenUrl)
                    .headers(h -> h.setBasicAuth(clientId, clientSecret))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .exchange((request, result) -> {
                        if (!result.getStatusCode().is2xxSuccessful()) {
                            throw new PrecaUnavailableException(
                                    "el endpoint de token respondió " + result.getStatusCode().value(), null);
                        }
                        return result.bodyTo(TokenResponse.class);
                    });
            if (response == null || response.accessToken() == null) {
                throw new PrecaUnavailableException("el endpoint de token no devolvió token", null);
            }
            this.token = response.accessToken();
            this.expiresAt = clock.instant().plusSeconds(response.expiresIn() > 0 ? response.expiresIn() : 300);
        } catch (ResourceAccessException e) {
            throw new PrecaUnavailableException("el endpoint de token no es alcanzable", e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenResponse(@JsonProperty("access_token") String accessToken,
                         @JsonProperty("expires_in") long expiresIn) {
    }
}
