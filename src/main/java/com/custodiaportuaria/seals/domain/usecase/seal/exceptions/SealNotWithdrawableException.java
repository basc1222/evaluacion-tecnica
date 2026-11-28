package com.custodiaportuaria.seals.domain.usecase.seal.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class SealNotWithdrawableException extends DomainException {

    public SealNotWithdrawableException(String serial) {
        super("El precinto " + serial + " no se puede retirar: no está INSTALADO");
    }
}
