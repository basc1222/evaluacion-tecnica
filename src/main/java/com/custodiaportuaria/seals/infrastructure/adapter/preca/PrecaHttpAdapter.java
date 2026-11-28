package com.custodiaportuaria.seals.infrastructure.adapter.preca;

import com.custodiaportuaria.seals.domain.gateway.PrecaGateway;
import com.custodiaportuaria.seals.domain.gateway.PrecaRejectedException;
import com.custodiaportuaria.seals.domain.gateway.PrecaUnavailableException;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * HTTP adapter for the PRECA contract. Errors are translated: 400 -> PrecaRejectedException
 * (not retryable), 503/5xx/timeout/network/401 -> PrecaUnavailableException (retryable).
 * The notice payload (it contains the driver cedula) is never logged or put in exception messages.
 */
public class PrecaHttpAdapter implements PrecaGateway {

    static final String NOTICES_PATH = "/v2/avisos-precintado";

    private final RestClient restClient;
    private final PrecaTokenProvider tokenProvider;
    private final String nitOperator;

    public PrecaHttpAdapter(RestClient restClient, PrecaTokenProvider tokenProvider, String nitOperator) {
        this.restClient = restClient;
        this.tokenProvider = tokenProvider;
        this.nitOperator = nitOperator;
    }

    @Override
    public Optional<String> findRadicado(Declaration declaration, Serial serial) {
        try {
            List<FiledNotice> notices = restClient.get()
                    .uri(uri -> uri.path(NOTICES_PATH)
                            .queryParam("declaracion", declaration.value())
                            .queryParam("serial", serial.value()).build())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.token())
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange((request, response) -> {
                        int status = response.getStatusCode().value();
                        if (status == 200) {
                            return response.bodyTo(new ParameterizedTypeReference<List<FiledNotice>>() { });
                        }
                        throw unexpected(status);
                    });
            if (notices == null) {
                return Optional.empty();
            }
            // PRECA does not deduplicate: if duplicates already exist, keep the earliest one.
            return notices.stream()
                    .filter(n -> n.radicado() != null && !n.radicado().isBlank())
                    .min(Comparator.comparing(n -> n.receivedAtUtc() == null ? "" : n.receivedAtUtc()))
                    .map(FiledNotice::radicado);
        } catch (ResourceAccessException e) {
            throw new PrecaUnavailableException("falló la conexión o se agotó el tiempo de espera", e);
        }
    }

    @Override
    public String submitNotice(Installation installation) {
        try {
            NoticeRequest body = new NoticeRequest(nitOperator, installation.declaration().value(),
                    installation.container().value(), installation.serial().value(),
                    DateTimeFormatter.ISO_INSTANT.format(installation.installedAt()), installation.plate(),
                    installation.driver().cedula());
            RadicadoResponse response = restClient.post()
                    .uri(NOTICES_PATH)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .exchange((request, result) -> {
                        int status = result.getStatusCode().value();
                        if (status == 201) {
                            return result.bodyTo(RadicadoResponse.class);
                        }
                        throw unexpected(status);
                    });
            if (response == null || response.radicado() == null || response.radicado().isBlank()) {
                throw new PrecaUnavailableException("respuesta 201 sin radicado", null);
            }
            return response.radicado();
        } catch (ResourceAccessException e) {
            throw new PrecaUnavailableException("falló la conexión o se agotó el tiempo de espera", e);
        }
    }

    private RuntimeException unexpected(int status) {
        if (status == 400) {
            return new PrecaRejectedException(status);
        }
        if (status == 401) {
            tokenProvider.invalidate();
        }
        return new PrecaUnavailableException("estado " + status, null);
    }

    /** Exact body documented by PRECA. Do not add or remove fields. */
    record NoticeRequest(@JsonProperty("nit_operador") String nitOperador,
                         @JsonProperty("declaracion") String declaration,
                         @JsonProperty("contenedor") String container,
                         @JsonProperty("serial") String serial,
                         @JsonProperty("fecha_hora_utc") String dateTimeUtc,
                         @JsonProperty("placa") String plate,
                         @JsonProperty("conductor_cedula") String driverCedula) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RadicadoResponse(@JsonProperty("radicado") String radicado) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record FiledNotice(@JsonProperty("radicado") String radicado,
                       @JsonProperty("fecha_recepcion_utc") String receivedAtUtc) {
    }
}
