package com.custodiaportuaria.seals.domain.gateway;

/** PRECA could not serve the call (503, other 5xx, timeout, network). Retryable. */
public class PrecaUnavailableException extends GatewayException {

    public PrecaUnavailableException(String reason, Throwable cause) {
        super("PRECA no disponible: " + reason, cause);
    }
}
