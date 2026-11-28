package com.custodiaportuaria.seals.domain.usecase.seal.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidSerialException extends DomainException {

    public InvalidSerialException(String serial) {
        super("Invalid seal serial: '" + serial + "'. Expected format: PM-NNNNNNN or PE-NNNNNNN");
    }
}
