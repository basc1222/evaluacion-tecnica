package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidContainerException extends DomainException {

    public InvalidContainerException(String container) {
        super("Invalid container number: '" + container + "'. Expected format: 4 uppercase letters followed by 7 digits");
    }
}
