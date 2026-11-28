package com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidPageNumberException extends DomainException {

    public InvalidPageNumberException(int page) {
        super("Invalid page number: " + page + ". It must be 0 or greater");
    }
}
