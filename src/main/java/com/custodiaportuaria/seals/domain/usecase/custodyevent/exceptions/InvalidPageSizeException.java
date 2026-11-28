package com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions;

import com.custodiaportuaria.seals.domain.model.custodyevent.vob.PageSpec;
import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidPageSizeException extends DomainException {

    public InvalidPageSizeException(int size) {
        super("Tamaño de página inválido: " + size + ". Debe estar entre 1 y " + PageSpec.MAX_SIZE);
    }
}
