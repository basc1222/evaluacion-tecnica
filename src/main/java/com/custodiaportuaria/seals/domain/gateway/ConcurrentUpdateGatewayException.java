package com.custodiaportuaria.seals.domain.gateway;

/** The seal was modified by someone else between read and write (optimistic lock). */
public class ConcurrentUpdateGatewayException extends GatewayException {

    public ConcurrentUpdateGatewayException(String serial, Throwable cause) {
        super("Seal " + serial + " was modified concurrently", cause);
    }
}
