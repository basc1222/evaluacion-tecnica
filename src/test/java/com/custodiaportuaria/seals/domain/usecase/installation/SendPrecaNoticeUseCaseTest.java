package com.custodiaportuaria.seals.domain.usecase.installation;

import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.PrecaGateway;
import com.custodiaportuaria.seals.domain.gateway.PrecaRejectedException;
import com.custodiaportuaria.seals.domain.gateway.PrecaUnavailableException;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.PrecaNoticeStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static com.custodiaportuaria.seals.TestData.NOW;
import static com.custodiaportuaria.seals.TestData.newInstallation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SendPrecaNoticeUseCaseTest {

    @Mock
    private PrecaGateway precaGateway;
    @Mock
    private InstallationRepositoryGateway installationRepository;

    private SendPrecaNoticeUseCase useCase;
    private Installation installation;

    @BeforeEach
    void setUp() {
        useCase = new SendPrecaNoticeUseCase(precaGateway, installationRepository, Clock.fixed(NOW, ZoneOffset.UTC));
        installation = newInstallation("PM-0045101", "TGHU4471201", "DEX-2026-118204");
    }

    @Test
    void postsOnlyAfterCheckingThatNoRadicadoExists() {
        when(precaGateway.findRadicado(installation.declaration(), installation.serial())).thenReturn(Optional.empty());
        when(precaGateway.submitNotice(installation)).thenReturn("R-26-0558120");

        useCase.execute(installation);

        ArgumentCaptor<CustodyEvent> captor = ArgumentCaptor.forClass(CustodyEvent.class);
        verify(installationRepository).registerPrecaNotice(any(), captor.capture());
        assertEquals(PrecaNoticeStatus.RADICADO, installation.precaNotice());
        assertEquals("R-26-0558120", installation.radicado().orElseThrow());
        assertEquals(CustodyEventType.AVISO_RADICADO, captor.getValue().type());
        assertEquals(NOW, captor.getValue().occurredAt());
        assertEquals("Aviso a PRECA radicado con el número R-26-0558120", captor.getValue().detail());
    }

    @Test
    void existingRadicadoIsReusedAndPostIsNeverCalled() {
        when(precaGateway.findRadicado(installation.declaration(), installation.serial()))
                .thenReturn(Optional.of("R-26-0000001"));

        useCase.execute(installation);

        verify(precaGateway, never()).submitNotice(any());
        assertEquals("R-26-0000001", installation.radicado().orElseThrow());
        verify(installationRepository).registerPrecaNotice(any(), any());
    }

    @Test
    void alreadyFiledInstallationDoesNothing() {
        installation.markPrecaNoticeFiled("R-1");

        useCase.execute(installation);

        verifyNoInteractions(precaGateway, installationRepository);
    }

    @Test
    void unavailablePrecaPropagatesAndLeavesTheNoticePending() {
        when(precaGateway.findRadicado(any(), any())).thenReturn(Optional.empty());
        when(precaGateway.submitNotice(installation)).thenThrow(new PrecaUnavailableException("503", null));

        assertThrows(PrecaUnavailableException.class, () -> useCase.execute(installation));

        assertEquals(PrecaNoticeStatus.PENDIENTE, installation.precaNotice());
        verify(installationRepository, never()).registerPrecaNotice(any(), any());
    }

    @Test
    void rejectedNoticePropagates() {
        when(precaGateway.findRadicado(any(), any())).thenReturn(Optional.empty());
        when(precaGateway.submitNotice(installation)).thenThrow(new PrecaRejectedException(400));

        assertThrows(PrecaRejectedException.class, () -> useCase.execute(installation));
    }
}
