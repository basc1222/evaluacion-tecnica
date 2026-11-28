package com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidDateRangeException extends DomainException {

    public InvalidDateRangeException() {
        super("Rango de fechas inválido: 'desde' debe ser anterior o igual a 'hasta'");
    }
}
