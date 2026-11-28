package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InstallationAlreadyClosedException extends DomainException {

    public InstallationAlreadyClosedException(String installationId) {
        super("La instalación " + installationId + " ya está cerrada");
    }
}
