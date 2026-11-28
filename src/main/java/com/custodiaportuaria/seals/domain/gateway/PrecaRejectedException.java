package com.custodiaportuaria.seals.domain.gateway;

/** PRECA rejected the notice as invalid (400). Not retryable. The payload is never echoed (sensitive data). */
public class PrecaRejectedException extends GatewayException {

    public PrecaRejectedException(int status) {
        super("PRECA rejected the notice with status " + status, null);
    }
}
