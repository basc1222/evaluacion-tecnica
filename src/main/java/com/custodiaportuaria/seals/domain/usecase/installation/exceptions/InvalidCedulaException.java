package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidCedulaException extends DomainException {

    /** The value is intentionally not part of the message: it is sensitive data and must never reach logs. */
    public InvalidCedulaException() {
        super("Invalid driver cedula: expected 6 to 12 digits");
    }
}
