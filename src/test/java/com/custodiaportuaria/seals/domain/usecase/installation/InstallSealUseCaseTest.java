package com.custodiaportuaria.seals.domain.usecase.installation;

import com.custodiaportuaria.seals.domain.gateway.ConcurrentUpdateGatewayException;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.SealRepositoryGateway;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.PrecaNoticeStatus;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.ContainerDeclarationConflictException;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotInstallableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static com.custodiaportuaria.seals.TestData.newInstallation;
import static com.custodiaportuaria.seals.TestData.seal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstallSealUseCaseTest {

    @Mock
    private SealRepositoryGateway sealRepository;
    @Mock
    private InstallationRepositoryGateway installationRepository;

    private InstallSealUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new InstallSealUseCase(sealRepository, installationRepository);
    }

    @Test
    void installsAvailableSealAndRegistersInstallationWithEvent() {
        // Seed: PM-0045101 is DISPONIBLE
        Installation installation = newInstallation("PM-0045101", "TGHU4471201", "DEX-2026-118204");
        when(sealRepository.findBySerial(Serial.of("PM-0045101")))
                .thenReturn(Optional.of(seal("PM-0045101", SealStatus.DISPONIBLE)));
        when(installationRepository.findActiveByContainer(Container.of("TGHU4471201"))).thenReturn(List.of());

        Installation result = useCase.execute(installation);

        ArgumentCaptor<Seal> sealCaptor = ArgumentCaptor.forClass(Seal.class);
        ArgumentCaptor<CustodyEvent> eventCaptor = ArgumentCaptor.forClass(CustodyEvent.class);
        verify(installationRepository).registerInstallation(sealCaptor.capture(), any(), eventCaptor.capture());
        assertSame(installation, result);
        assertEquals(PrecaNoticeStatus.PENDIENTE, result.precaNotice());
        assertEquals(SealStatus.INSTALADO, sealCaptor.getValue().status());
        assertEquals(CustodyEventType.INSTALACION, eventCaptor.getValue().type());
        assertEquals("Precinto instalado con la declaración DEX-2026-118204", eventCaptor.getValue().detail());
        assertEquals("PM-0045101", eventCaptor.getValue().reportedSerial());
        assertEquals("PM-0045101", eventCaptor.getValue().installedSeal().orElseThrow().value());
        assertEquals("TGHU4471201", eventCaptor.getValue().container().value());
    }

    @Test
    void allowsSecondSealOnContainerWithTheSameActiveDeclaration() {
        // Seed: TGHU4471201 already has PM-0045103 active with DEX-2026-118204
        Installation installation = newInstallation("PM-0045101", "TGHU4471201", "DEX-2026-118204");
        when(sealRepository.findBySerial(Serial.of("PM-0045101")))
                .thenReturn(Optional.of(seal("PM-0045101", SealStatus.DISPONIBLE)));
        when(installationRepository.findActiveByContainer(Container.of("TGHU4471201")))
                .thenReturn(List.of(com.custodiaportuaria.seals.TestData.activeInstallation(
                        "PM-0045103", "TGHU4471201", "DEX-2026-118204")));

        useCase.execute(installation);

        verify(installationRepository).registerInstallation(any(), any(), any());
    }

    @Test
    void sealThatDoesNotExistIsNotInstallable() {
        Installation installation = newInstallation("PM-0049999", "TGHU4471201", "DEX-2026-118204");
        when(sealRepository.findBySerial(Serial.of("PM-0049999"))).thenReturn(Optional.empty());

        SealNotInstallableException ex = assertThrows(SealNotInstallableException.class,
                () -> useCase.execute(installation));

        assertEquals("El precinto PM-0049999 no se puede instalar: no existe o no está DISPONIBLE", ex.getMessage());
        verify(installationRepository, never()).registerInstallation(any(), any(), any());
    }

    // Seeds: INSTALADO, RETIRADO, CON_NOVEDAD and ANULADO seals can never be installed again
    @ParameterizedTest
    @CsvSource({"PM-0045103,INSTALADO", "PM-0045105,RETIRADO", "PM-0045106,CON_NOVEDAD", "PM-0045107,ANULADO"})
    void sealNotAvailableIsNotInstallable(String serial, SealStatus status) {
        Installation installation = newInstallation(serial, "TGHU4471201", "DEX-2026-118204");
        when(sealRepository.findBySerial(Serial.of(serial))).thenReturn(Optional.of(seal(serial, status)));

        assertThrows(SealNotInstallableException.class, () -> useCase.execute(installation));

        verify(installationRepository, never()).registerInstallation(any(), any(), any());
    }

    @Test
    void containerWithADifferentActiveDeclarationIsRejected() {
        // Seed: TGHU4471201 travels with DEX-2026-118204; a DIM declaration must be refused
        Installation installation = newInstallation("PM-0045101", "TGHU4471201", "DIM-2026-090311");
        when(sealRepository.findBySerial(Serial.of("PM-0045101")))
                .thenReturn(Optional.of(seal("PM-0045101", SealStatus.DISPONIBLE)));
        when(installationRepository.findActiveByContainer(Container.of("TGHU4471201")))
                .thenReturn(List.of(com.custodiaportuaria.seals.TestData.activeInstallation(
                        "PM-0045103", "TGHU4471201", "DEX-2026-118204")));

        ContainerDeclarationConflictException ex = assertThrows(ContainerDeclarationConflictException.class,
                () -> useCase.execute(installation));

        assertEquals("El contenedor TGHU4471201 ya viaja con otra declaración activa distinta", ex.getMessage());
        verify(installationRepository, never()).registerInstallation(any(), any(), any());
    }

    @Test
    void concurrentInstallationOfTheSameSealIsReportedAsNotInstallable() {
        Installation installation = newInstallation("PM-0045101", "TGHU4471201", "DEX-2026-118204");
        when(sealRepository.findBySerial(Serial.of("PM-0045101")))
                .thenReturn(Optional.of(seal("PM-0045101", SealStatus.DISPONIBLE)));
        when(installationRepository.findActiveByContainer(Container.of("TGHU4471201"))).thenReturn(List.of());
        doThrow(new ConcurrentUpdateGatewayException("PM-0045101", new RuntimeException("lock")))
                .when(installationRepository).registerInstallation(any(), any(), any());

        assertThrows(SealNotInstallableException.class, () -> useCase.execute(installation));
    }
}
