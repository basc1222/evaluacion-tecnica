package com.custodiaportuaria.seals.domain.usecase.seal.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class SealNotWithdrawableException extends DomainException {

    public SealNotWithdrawableException(String serial) {
        super("Seal " + serial + " cannot be withdrawn: it is not INSTALADO");
    }
}
