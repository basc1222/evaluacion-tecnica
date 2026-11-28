package com.custodiaportuaria.seals.domain.usecase.seal.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidSerialException extends DomainException {

    public InvalidSerialException(String serial) {
        super("Serial de precinto inválido: '" + serial + "'. Formato esperado: PM-NNNNNNN o PE-NNNNNNN");
    }
}
