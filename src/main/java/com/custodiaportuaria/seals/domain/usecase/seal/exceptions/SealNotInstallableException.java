package com.custodiaportuaria.seals.domain.usecase.seal.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class SealNotInstallableException extends DomainException {

    public SealNotInstallableException(String serial) {
        super("Seal " + serial + " cannot be installed: it does not exist or is not DISPONIBLE");
    }
}
