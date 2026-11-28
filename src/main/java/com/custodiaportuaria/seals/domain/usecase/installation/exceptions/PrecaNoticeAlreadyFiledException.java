package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class PrecaNoticeAlreadyFiledException extends DomainException {

    public PrecaNoticeAlreadyFiledException(String installationId) {
        super("PRECA notice of installation " + installationId + " is already RADICADO");
    }
}
