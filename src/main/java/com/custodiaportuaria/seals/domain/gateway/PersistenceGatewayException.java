package com.custodiaportuaria.seals.domain.gateway;

public class PersistenceGatewayException extends GatewayException {

    public PersistenceGatewayException(Throwable cause) {
        super("Persistence operation failed", cause);
    }
}
