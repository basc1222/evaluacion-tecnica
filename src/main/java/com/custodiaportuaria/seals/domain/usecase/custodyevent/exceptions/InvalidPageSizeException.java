package com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions;

import com.custodiaportuaria.seals.domain.model.custodyevent.vob.PageSpec;
import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidPageSizeException extends DomainException {

    public InvalidPageSizeException(int size) {
        super("Invalid page size: " + size + ". It must be between 1 and " + PageSpec.MAX_SIZE);
    }
}
