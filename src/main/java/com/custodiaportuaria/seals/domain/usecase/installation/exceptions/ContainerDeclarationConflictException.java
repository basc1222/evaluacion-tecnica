package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class ContainerDeclarationConflictException extends DomainException {

    public ContainerDeclarationConflictException(String container) {
        super("Container " + container + " already travels with a different active declaration");
    }
}
