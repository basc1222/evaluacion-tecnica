package com.custodiaportuaria.seals.domain.usecase.installation;

import com.custodiaportuaria.seals.domain.gateway.ConcurrentUpdateGatewayException;
import com.custodiaportuaria.seals.domain.gateway.CustodyEventRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.SealRepositoryGateway;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.custodyevent.PhysicalState;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.custodiaportuaria.seals.TestData.activeInstallation;
import static com.custodiaportuaria.seals.TestData.seal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WithdrawSealUseCaseTest {

    private static final Container CONTAINER = Container.of("TGHU4471201");
    private static final Instant AT = Instant.parse("2026-11-19T15:00:00Z");

    @Mock
    private SealRepositoryGateway sealRepository;
    @Mock
    private InstallationRepositoryGateway installationRepository;
    @Mock
    private CustodyEventRepositoryGateway eventRepository;

    private WithdrawSealUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new WithdrawSealUseCase(sealRepository, installationRepository, eventRepository);
    }

    private void givenActive(Installation... installations) {
        when(eventRepository.findWithdrawalEvent(any(), any(), any())).thenReturn(Optional.empty());
        when(installationRepository.findActiveByContainer(CONTAINER)).thenReturn(List.of(installations));
    }

    private void givenSeal(String serial, SealStatus status) {
        when(sealRepository.findBySerial(Serial.of(serial))).thenReturn(Optional.of(seal(serial, status)));
    }

    private CustodyEvent withdraw(String reported, PhysicalState state) {
        return useCase.execute(CONTAINER, reported, state, AT, "OP-9", "BUN");
    }

    @Test
    void matchingSerialAndIntactIsARegularWithdrawal() {
        // Seed: PM-0045103 INSTALADO on TGHU4471201
        Installation installation = activeInstallation("PM-0045103", "TGHU4471201", "DEX-2026-118204");
        givenActive(installation);
        givenSeal("PM-0045103", SealStatus.INSTALADO);

        CustodyEvent event = withdraw("PM-0045103", PhysicalState.INTACTO);

        ArgumentCaptor<Seal> sealCaptor = ArgumentCaptor.forClass(Seal.class);
        verify(installationRepository).registerClosure(sealCaptor.capture(), any(), any());
        assertEquals(CustodyEventType.RETIRO, event.type());
        assertEquals("Precinto retirado en estado INTACTO, operario OP-9", event.detail());
        assertEquals(SealStatus.RETIRADO, sealCaptor.getValue().status());
        assertFalse(installation.isActive());
        assertEquals(AT, installation.closedAt().orElseThrow());
        assertEquals("PM-0045103", event.reportedSerial());
        assertEquals("PM-0045103", event.installedSeal().orElseThrow().value());
    }

    @Test
    void readingTheOlderSealOfAContainerWithTwoSealsWithdrawsThatOne() {
        // Seed: TGHU4471201 carries PM-0045104 (most recent) and PM-0045103
        Installation newer = activeInstallation("PM-0045104", "TGHU4471201", "DEX-2026-118204");
        Installation older = activeInstallation("PM-0045103", "TGHU4471201", "DEX-2026-118204");
        givenActive(newer, older);
        givenSeal("PM-0045103", SealStatus.INSTALADO);

        CustodyEvent event = withdraw("PM-0045103", PhysicalState.INTACTO);

        assertEquals(CustodyEventType.RETIRO, event.type());
        assertFalse(older.isActive());
        assertTrue(newer.isActive());
    }

    @Test
    void damagedSealWithMatchingSerialIsANovelty() {
        Installation installation = activeInstallation("PM-0045103", "TGHU4471201", "DEX-2026-118204");
        givenActive(installation);
        givenSeal("PM-0045103", SealStatus.INSTALADO);

        CustodyEvent event = withdraw("PM-0045103", PhysicalState.DANADO);

        ArgumentCaptor<Seal> sealCaptor = ArgumentCaptor.forClass(Seal.class);
        verify(installationRepository).registerClosure(sealCaptor.capture(), any(), any());
        assertEquals(CustodyEventType.NOVEDAD, event.type());
        assertEquals(SealStatus.CON_NOVEDAD, sealCaptor.getValue().status());
        assertEquals("Novedad: serial leído PM-0045103, estado físico DANADO, precinto instalado PM-0045103, "
                + "operario OP-9", event.detail());
        assertFalse(installation.isActive());
    }

    @Test
    void differentSerialIsANoveltyRecordedWithWhatTheOperatorReportedAndFlagsTheInstalledSeal() {
        Installation installation = activeInstallation("PM-0045103", "TGHU4471201", "DEX-2026-118204");
        givenActive(installation);
        givenSeal("PM-0045103", SealStatus.INSTALADO);

        CustodyEvent event = withdraw("PM-0045199", PhysicalState.INTACTO);

        ArgumentCaptor<Seal> sealCaptor = ArgumentCaptor.forClass(Seal.class);
        verify(installationRepository).registerClosure(sealCaptor.capture(), any(), any());
        assertEquals(CustodyEventType.NOVEDAD, event.type());
        assertEquals("PM-0045199", event.reportedSerial());
        assertEquals("PM-0045103", event.installedSeal().orElseThrow().value());
        assertEquals(SealStatus.CON_NOVEDAD, sealCaptor.getValue().status());
        assertEquals("Novedad: serial leído PM-0045199, estado físico INTACTO, precinto instalado PM-0045103, "
                + "operario OP-9", event.detail());
    }

    @Test
    void malformedReportedSerialIsStillRecordedAsNoveltyNeverRejected() {
        Installation installation = activeInstallation("PM-0045103", "TGHU4471201", "DEX-2026-118204");
        givenActive(installation);
        givenSeal("PM-0045103", SealStatus.INSTALADO);

        CustodyEvent event = withdraw("garbled-??", PhysicalState.INTACTO);

        assertEquals(CustodyEventType.NOVEDAD, event.type());
        assertEquals("garbled-??", event.reportedSerial());
    }

    @Test
    void noActiveInstallationRecordsANoveltyWithoutInstalledSeal() {
        givenActive();

        CustodyEvent event = withdraw("PM-0045105", PhysicalState.INTACTO);

        verify(eventRepository).save(event);
        verify(installationRepository, never()).registerClosure(any(), any(), any());
        assertEquals(CustodyEventType.NOVEDAD, event.type());
        assertEquals("PM-0045105", event.reportedSerial());
        assertTrue(event.installedSeal().isEmpty());
        assertEquals("Novedad: serial leído PM-0045105, estado físico INTACTO, precinto instalado ninguno, "
                + "operario OP-9", event.detail());
    }

    @Test
    void retriedRequestReturnsTheExistingEventAndRecordsNothingNew() {
        CustodyEvent previous = CustodyEvent.initNew(CustodyEventType.RETIRO, Serial.of("PM-0045103"), "PM-0045103",
                CONTAINER, AT, "BUN", "d");
        when(eventRepository.findWithdrawalEvent(CONTAINER, "PM-0045103", AT)).thenReturn(Optional.of(previous));

        CustodyEvent event = withdraw("PM-0045103", PhysicalState.INTACTO);

        assertSame(previous, event);
        verify(eventRepository, never()).save(any());
        verify(installationRepository, never()).registerClosure(any(), any(), any());
    }

    @Test
    void inconsistentSealStatusDegradesToNoveltyInsteadOfFailing() {
        Installation installation = activeInstallation("PM-0045103", "TGHU4471201", "DEX-2026-118204");
        givenActive(installation);
        givenSeal("PM-0045103", SealStatus.RETIRADO);

        CustodyEvent event = withdraw("PM-0045103", PhysicalState.INTACTO);

        assertEquals(CustodyEventType.NOVEDAD, event.type());
        verify(installationRepository).registerClosure(any(), any(), any());
    }

    @Test
    void concurrentUpdateIsRetriedOnceSoTheNoveltyIsNotLost() {
        // each read returns fresh objects, as the real adapter does
        when(eventRepository.findWithdrawalEvent(any(), any(), any())).thenReturn(Optional.empty());
        when(installationRepository.findActiveByContainer(CONTAINER)).thenReturn(
                List.of(activeInstallation("PM-0045103", "TGHU4471201", "DEX-2026-118204")),
                List.of(activeInstallation("PM-0045103", "TGHU4471201", "DEX-2026-118204")));
        when(sealRepository.findBySerial(Serial.of("PM-0045103"))).thenReturn(
                Optional.of(seal("PM-0045103", SealStatus.INSTALADO)),
                Optional.of(seal("PM-0045103", SealStatus.INSTALADO)));
        doThrow(new ConcurrentUpdateGatewayException("PM-0045103", new RuntimeException("lock")))
                .doNothing()
                .when(installationRepository).registerClosure(any(), any(), any());

        CustodyEvent event = withdraw("PM-0045103", PhysicalState.DANADO);

        assertEquals(CustodyEventType.NOVEDAD, event.type());
    }

    @Test
    void missingPhysicalStateOrOperatorIsRejected() {
        assertThrows(RequiredFieldException.class,
                () -> useCase.execute(CONTAINER, "PM-0045103", null, AT, "OP-9", "BUN"));
        assertThrows(RequiredFieldException.class,
                () -> useCase.execute(CONTAINER, "PM-0045103", PhysicalState.INTACTO, AT, " ", "BUN"));
    }
}
