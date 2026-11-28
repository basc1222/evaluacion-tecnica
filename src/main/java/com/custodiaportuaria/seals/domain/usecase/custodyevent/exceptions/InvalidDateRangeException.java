package com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidDateRangeException extends DomainException {

    public InvalidDateRangeException() {
        super("Invalid date range: 'desde' must be before or equal to 'hasta'");
    }
}
