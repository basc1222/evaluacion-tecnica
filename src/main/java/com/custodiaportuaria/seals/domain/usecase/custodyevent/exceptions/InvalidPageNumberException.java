package com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidPageNumberException extends DomainException {

    public InvalidPageNumberException(int page) {
        super("Número de página inválido: " + page + ". Debe ser 0 o mayor");
    }
}
