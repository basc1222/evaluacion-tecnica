package com.custodiaportuaria.seals.domain.model.installation.vob;

import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.InvalidDeclarationException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DeclarationTest {

    @ParameterizedTest
    @ValueSource(strings = {"DEX-2026-118204", "DIM-2026-090311"})
    void validSeedDeclarations(String value) {
        assertEquals(value, Declaration.of(value).value());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "DEX-26-118204", "DEX-2026-11820", "DXX-2026-118204", "dex-2026-118204", "DEX2026118204"})
    void invalidDeclarationThrows(String value) {
        assertThrows(InvalidDeclarationException.class, () -> Declaration.of(value));
    }
}
