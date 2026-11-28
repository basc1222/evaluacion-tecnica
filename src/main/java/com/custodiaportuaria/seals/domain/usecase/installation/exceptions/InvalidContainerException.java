package com.custodiaportuaria.seals.domain.usecase.installation.exceptions;

import com.custodiaportuaria.seals.domain.usecase.exceptions.DomainException;

public class InvalidContainerException extends DomainException {

    public InvalidContainerException(String container) {
        super("Número de contenedor inválido: '" + container + "'. Formato esperado: 4 letras mayúsculas seguidas de 7 dígitos");
    }
}
