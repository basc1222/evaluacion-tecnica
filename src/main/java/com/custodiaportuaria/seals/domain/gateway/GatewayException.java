package com.custodiaportuaria.seals.domain.gateway;

/** Base for failures of outbound ports (persistence, PRECA). Always keeps the original cause. */
public abstract class GatewayException extends RuntimeException {

    protected GatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
