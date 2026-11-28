package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class ContainerDeclarationConflictException extends DomainException {

    public ContainerDeclarationConflictException(String container) {
        super("El contenedor " + container + " ya viaja con otra declaración activa distinta");
    }
}
