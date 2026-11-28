package com.custodiaportuaria.seals.domain.usecase.seal.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class SealNotFoundException extends DomainException {

    public SealNotFoundException(String serial) {
        super("Seal " + serial + " was not found");
    }
}
