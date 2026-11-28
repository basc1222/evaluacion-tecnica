package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class PrecaNoticeAlreadyFiledException extends DomainException {

    public PrecaNoticeAlreadyFiledException(String installationId) {
        super("El aviso a PRECA de la instalación " + installationId + " ya está RADICADO");
    }
}
