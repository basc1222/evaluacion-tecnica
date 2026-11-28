package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidDeclarationException extends DomainException {

    public InvalidDeclarationException(String declaration) {
        super("Invalid declaration code: '" + declaration + "'. Expected format: DEX-YYYY-NNNNNN or DIM-YYYY-NNNNNN");
    }
}
