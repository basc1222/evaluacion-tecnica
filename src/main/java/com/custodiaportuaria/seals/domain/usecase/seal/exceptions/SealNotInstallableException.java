package com.custodiaportuaria.seals.domain.usecase.seal.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class SealNotInstallableException extends DomainException {

    public SealNotInstallableException(String serial) {
        super("El precinto " + serial + " no se puede instalar: no existe o no está DISPONIBLE");
    }
}
