package com.custodiaportuaria.seals.infrastructure.adapter.preca;

import com.custodiaportuaria.seals.TestData;
import com.custodiaportuaria.seals.domain.gateway.PrecaRejectedException;
import com.custodiaportuaria.seals.domain.gateway.PrecaUnavailableException;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Contract test against a fake PRECA (WireMock): payload shape, auth header, and 201/400/503/timeout handling. */
@WireMockTest
class PrecaHttpAdapterContractTest {

    private static final String CEDULA = "1032457781";
    private static final ObjectMapper JSON = new ObjectMapper();

    private PrecaHttpAdapter adapter;
    private Installation installation;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wm) {
        var client = PrecaRestClients.create(wm.getHttpBaseUrl(), 500, 400);
        var tokens = new PrecaTokenProvider(client, wm.getHttpBaseUrl() + "/oauth/token", "client-1", "secret-1",
                Clock.systemUTC());
        adapter = new PrecaHttpAdapter(client, tokens, "900123456-7");
        installation = TestData.newInstallation("PM-0045101", "TGHU4471201", "DEX-2026-118204");
        stubFor(post(urlEqualTo("/oauth/token")).willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"access_token\":\"tok-1\",\"token_type\":\"Bearer\",\"expires_in\":300}")));
    }

    @Test
    void postSendsExactlyTheDocumentedPayloadWithBearerToken() throws Exception {
        stubFor(post(urlEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(201)
                .withHeader("Content-Type", "application/json").withBody("{\"radicado\":\"R-26-0558120\"}")));

        String radicado = adapter.submitNotice(installation);

        assertEquals("R-26-0558120", radicado);
        verify(postRequestedFor(urlEqualTo("/v2/avisos-precintado"))
                .withHeader("Authorization", equalTo("Bearer tok-1"))
                .withHeader("Content-Type", containing("application/json")));
        String body = com.github.tomakehurst.wiremock.client.WireMock
                .findAll(postRequestedFor(urlEqualTo("/v2/avisos-precintado"))).get(0).getBodyAsString();
        JsonNode json = JSON.readTree(body);
        List<String> fields = new ArrayList<>();
        json.fieldNames().forEachRemaining(fields::add);
        assertEquals(List.of("nit_operador", "declaracion", "contenedor", "serial", "fecha_hora_utc", "placa",
                "conductor_cedula"), fields);
        assertEquals("900123456-7", json.get("nit_operador").asText());
        assertEquals("DEX-2026-118204", json.get("declaracion").asText());
        assertEquals("TGHU4471201", json.get("contenedor").asText());
        assertEquals("PM-0045101", json.get("serial").asText());
        assertEquals("2026-11-17T11:12:40Z", json.get("fecha_hora_utc").asText());
        assertEquals("SXK482", json.get("placa").asText());
        assertEquals(CEDULA, json.get("conductor_cedula").asText());
        assertFalse(body.contains("Ospina"), "driver name must not be sent");
        assertFalse(body.contains("3001234567"), "driver phone must not be sent");
    }

    @Test
    void tokenIsRequestedWithClientCredentialsAndCached() {
        stubFor(post(urlEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(201)
                .withHeader("Content-Type", "application/json").withBody("{\"radicado\":\"R-1\"}")));

        adapter.submitNotice(installation);
        adapter.submitNotice(installation);

        verify(1, postRequestedFor(urlEqualTo("/oauth/token"))
                .withHeader("Authorization", equalTo("Basic Y2xpZW50LTE6c2VjcmV0LTE="))
                .withRequestBody(containing("grant_type=client_credentials")));
    }

    @Test
    void status400IsRejectedWithoutRetryableSemanticsAndDoesNotLeakThePayload() {
        stubFor(post(urlEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(400)
                .withBody("{\"error\":\"bad notice " + CEDULA + "\"}")));

        PrecaRejectedException ex = assertThrows(PrecaRejectedException.class, () -> adapter.submitNotice(installation));

        assertFalse(ex.getMessage().contains(CEDULA));
    }

    @Test
    void status503IsUnavailable() {
        stubFor(post(urlEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(503)));

        PrecaUnavailableException ex = assertThrows(PrecaUnavailableException.class,
                () -> adapter.submitNotice(installation));

        assertFalse(ex.getMessage().contains(CEDULA));
    }

    @Test
    void timeoutIsUnavailable() {
        stubFor(post(urlEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(201)
                .withHeader("Content-Type", "application/json").withBody("{\"radicado\":\"R-1\"}")
                .withFixedDelay(1500)));

        PrecaUnavailableException ex = assertThrows(PrecaUnavailableException.class,
                () -> adapter.submitNotice(installation));

        assertTrue(ex.getCause() != null, "the original cause is kept");
    }

    @Test
    void created201WithoutRadicadoIsUnavailable() {
        stubFor(post(urlEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(201)
                .withHeader("Content-Type", "application/json").withBody("{}")));

        assertThrows(PrecaUnavailableException.class, () -> adapter.submitNotice(installation));
    }

    @Test
    void status401DropsTheCachedTokenSoTheNextCallAsksForANewOne() {
        stubFor(post(urlEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(401)));

        assertThrows(PrecaUnavailableException.class, () -> adapter.submitNotice(installation));
        assertThrows(PrecaUnavailableException.class, () -> adapter.submitNotice(installation));

        verify(2, postRequestedFor(urlEqualTo("/oauth/token")));
    }

    @Test
    void getFindsExistingRadicadoAndKeepsTheEarliestWhenPrecaAlreadyHasDuplicates() {
        stubFor(get(urlPathEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("[{\"radicado\":\"R-LATE\",\"fecha_recepcion_utc\":\"2026-11-17T11:20:00Z\"},"
                        + "{\"radicado\":\"R-FIRST\",\"fecha_recepcion_utc\":\"2026-11-17T11:13:00Z\"}]")));

        Optional<String> radicado = adapter.findRadicado(Declaration.of("DEX-2026-118204"), Serial.of("PM-0045101"));

        assertEquals("R-FIRST", radicado.orElseThrow());
        verify(getRequestedFor(urlPathEqualTo("/v2/avisos-precintado"))
                .withQueryParam("declaracion", equalTo("DEX-2026-118204"))
                .withQueryParam("serial", equalTo("PM-0045101"))
                .withHeader("Authorization", equalTo("Bearer tok-1")));
    }

    @Test
    void getWithEmptyListMeansNoRadicado() {
        stubFor(get(urlPathEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json").withBody("[]")));

        assertTrue(adapter.findRadicado(Declaration.of("DEX-2026-118204"), Serial.of("PM-0045101")).isEmpty());
    }

    @Test
    void getFailureIsUnavailableSoTheCallerNeverPostsBlindly() {
        stubFor(get(urlPathEqualTo("/v2/avisos-precintado")).willReturn(aResponse().withStatus(503)));

        assertThrows(PrecaUnavailableException.class,
                () -> adapter.findRadicado(Declaration.of("DEX-2026-118204"), Serial.of("PM-0045101")));
    }
}
