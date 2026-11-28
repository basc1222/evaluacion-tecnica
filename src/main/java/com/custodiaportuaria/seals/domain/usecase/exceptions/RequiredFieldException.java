package com.custodiaportuaria.seals.domain.usecase.exceptions;

public class RequiredFieldException extends DomainException {

    public RequiredFieldException(String fieldName) {
        super("Required field is missing or blank: " + fieldName);
    }
}
