package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidDeclarationException extends DomainException {

    public InvalidDeclarationException(String declaration) {
        super("Código de declaración inválido: '" + declaration + "'. Formato esperado: DEX-AAAA-NNNNNN o DIM-AAAA-NNNNNN");
    }
}
