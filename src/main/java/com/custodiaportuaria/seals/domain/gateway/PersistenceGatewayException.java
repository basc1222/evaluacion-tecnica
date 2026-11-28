package com.custodiaportuaria.seals.domain.gateway;

public class PersistenceGatewayException extends GatewayException {

    public PersistenceGatewayException(Throwable cause) {
        super("Falló la operación de persistencia", cause);
    }
}
