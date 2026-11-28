package com.custodiaportuaria.seals.domain.model.installation.vob;

import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;
import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.InvalidCedulaException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DriverTest {

    @Test
    void validDriverMasksCedulaKeepingLastFourDigits() {
        Driver driver = Driver.of("1032457781", "Jhon Fredy Ospina", "3001234567");

        assertEquals("******7781", driver.maskedCedula());
        assertEquals("1032457781", driver.cedula());
    }

    @Test
    void toStringNeverExposesSensitiveData() {
        Driver driver = Driver.of("1032457781", "Jhon Fredy Ospina", "3001234567");

        String text = driver.toString();

        assertFalse(text.contains("1032457781"));
        assertFalse(text.contains("Ospina"));
        assertFalse(text.contains("3001234567"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void blankCedulaIsRequired(String cedula) {
        assertThrows(RequiredFieldException.class, () -> Driver.of(cedula, "Jhon", "3001234567"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "1234567890123", "10324A7781", "1032-45778"})
    void invalidCedulaFormatThrowsWithoutExposingValue(String cedula) {
        InvalidCedulaException ex = assertThrows(InvalidCedulaException.class,
                () -> Driver.of(cedula, "Jhon", "3001234567"));

        assertFalse(ex.getMessage().contains(cedula));
        assertEquals("Cédula del conductor inválida: se esperan de 6 a 12 dígitos", ex.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void blankNameIsRequired(String name) {
        RequiredFieldException ex = assertThrows(RequiredFieldException.class,
                () -> Driver.of("1032457781", name, "3001234567"));
        assertEquals("Campo obligatorio ausente o vacío: conductor.nombre", ex.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void blankPhoneIsRequired(String phone) {
        RequiredFieldException ex = assertThrows(RequiredFieldException.class,
                () -> Driver.of("1032457781", "Jhon", phone));
        assertEquals("Campo obligatorio ausente o vacío: conductor.celular", ex.getMessage());
    }
}
