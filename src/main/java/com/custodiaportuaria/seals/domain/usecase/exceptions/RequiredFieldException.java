package com.custodiaportuaria.seals.domain.usecase.exceptions;

public class RequiredFieldException extends DomainException {

    public RequiredFieldException(String fieldName) {
        super("Campo obligatorio ausente o vacío: " + fieldName);
    }
}
