package com.custodiaportuaria.seals.domain.model.seal;

import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.InvalidSerialException;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotInstallableException;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotWithdrawableException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SealTest {

    @Test
    void initNewStartsAvailableAndDerivesTypeFromPrefix() {
        Seal mechanical = Seal.initNew(Serial.of("PM-0045101"));
        Seal electronic = Seal.initNew(Serial.of("PE-0091802"));

        assertEquals(SealStatus.DISPONIBLE, mechanical.status());
        assertEquals(SealType.MECANICO, mechanical.type());
        assertEquals(SealType.ELECTRONICO, electronic.type());
    }

    @Test
    void installAvailableSealBecomesInstalled() {
        Seal seal = Seal.initLoaded(Serial.of("PM-0045101"), SealType.MECANICO, SealStatus.DISPONIBLE);

        seal.install();

        assertEquals(SealStatus.INSTALADO, seal.status());
    }

    // Seeds: PM-0045103 INSTALADO, PM-0045105 RETIRADO, PM-0045106 CON_NOVEDAD, PM-0045107 ANULADO
    @ParameterizedTest
    @EnumSource(value = SealStatus.class, names = {"INSTALADO", "RETIRADO", "CON_NOVEDAD", "ANULADO"})
    void installNonAvailableSealThrowsAndKeepsStatus(SealStatus status) {
        Seal seal = Seal.initLoaded(Serial.of("PM-0045103"), SealType.MECANICO, status);

        SealNotInstallableException ex = assertThrows(SealNotInstallableException.class, seal::install);

        assertEquals(status, seal.status());
        assertEquals("El precinto PM-0045103 no se puede instalar: no existe o no está DISPONIBLE", ex.getMessage());
    }

    @Test
    void withdrawInstalledSealBecomesRetirado() {
        Seal seal = Seal.initLoaded(Serial.of("PM-0045103"), SealType.MECANICO, SealStatus.INSTALADO);

        seal.withdraw();

        assertEquals(SealStatus.RETIRADO, seal.status());
    }

    @ParameterizedTest
    @EnumSource(value = SealStatus.class, names = {"DISPONIBLE", "RETIRADO", "CON_NOVEDAD", "ANULADO"})
    void withdrawNonInstalledSealThrows(SealStatus status) {
        Seal seal = Seal.initLoaded(Serial.of("PM-0045105"), SealType.MECANICO, status);

        SealNotWithdrawableException ex = assertThrows(SealNotWithdrawableException.class, seal::withdraw);

        assertEquals(status, seal.status());
        assertEquals("El precinto PM-0045105 no se puede retirar: no está INSTALADO", ex.getMessage());
    }

    @Test
    void markWithIssueBecomesConNovedad() {
        Seal seal = Seal.initLoaded(Serial.of("PM-0045103"), SealType.MECANICO, SealStatus.INSTALADO);

        seal.markWithIssue();

        assertEquals(SealStatus.CON_NOVEDAD, seal.status());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "PX-0045101", "PM-123", "pm-0045101", "PM-00451012", "0045101"})
    void invalidSerialThrows(String value) {
        assertThrows(InvalidSerialException.class, () -> Serial.of(value));
    }
}
