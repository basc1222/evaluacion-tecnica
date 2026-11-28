package com.custodiaportuaria.seals.domain.model.installation.vob;

import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.InvalidContainerException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ContainerTest {

    @ParameterizedTest
    @ValueSource(strings = {"TGHU4471201", "CAIU2290533", "MSKU7730412"})
    void validSeedContainers(String value) {
        assertEquals(value, Container.of(value).value());
    }

    @Test
    void equalsByValue() {
        assertEquals(Container.of("TGHU4471201"), Container.of("TGHU4471201"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "tghu4471201", "TGH4471201", "TGHU447120", "TGHU44712011", "TGHU44712O1", " TGHU4471201"})
    void invalidContainerThrows(String value) {
        InvalidContainerException ex = assertThrows(InvalidContainerException.class, () -> Container.of(value));
        assertEquals("Número de contenedor inválido: '" + value + "'. Formato esperado: 4 letras mayúsculas seguidas de 7 dígitos",
                ex.getMessage());
    }
}
