package com.custodiaportuaria.seals.domain.usecase.custodyevent;

import com.custodiaportuaria.seals.domain.gateway.CustodyEventRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.model.custodyevent.EventPage;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.DateRange;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.PageSpec;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.custodiaportuaria.seals.TestData.activeInstallation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetTraceabilityUseCaseTest {

    private static final Container CONTAINER = Container.of("TGHU4471201");
    private static final PageSpec PAGE = PageSpec.of(0, 50);

    @Mock
    private InstallationRepositoryGateway installationRepository;
    @Mock
    private CustodyEventRepositoryGateway eventRepository;

    private GetTraceabilityUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new GetTraceabilityUseCase(installationRepository, eventRepository);
    }

    @Test
    void withoutRangeItIsLimitedToTheCurrentTrip() {
        Instant tripStart = Instant.parse("2026-11-17T11:12:40Z");
        Declaration declaration = Declaration.of("DEX-2026-118204");
        when(installationRepository.findLatestByContainer(CONTAINER))
                .thenReturn(Optional.of(activeInstallation("PM-0045104", "TGHU4471201", "DEX-2026-118204")));
        when(installationRepository.findFirstInstalledAtByContainerAndDeclaration(CONTAINER, declaration))
                .thenReturn(Optional.of(tripStart));
        EventPage expected = EventPage.of(List.of(), true);
        when(eventRepository.findCustodyEvents(CONTAINER, DateRange.from(tripStart), PAGE)).thenReturn(expected);

        EventPage result = useCase.execute(CONTAINER, Optional.empty(), PAGE);

        assertSame(expected, result);
    }

    @Test
    void explicitRangeIsUsedAsIsWithoutLookingUpTheTrip() {
        DateRange range = DateRange.of(Instant.parse("2021-08-14T00:00:00Z"), Instant.parse("2026-11-03T00:00:00Z"));
        EventPage expected = EventPage.of(List.of(), false);
        when(eventRepository.findCustodyEvents(CONTAINER, range, PAGE)).thenReturn(expected);

        EventPage result = useCase.execute(CONTAINER, Optional.of(range), PAGE);

        assertSame(expected, result);
        verifyNoInteractions(installationRepository);
    }

    @Test
    void containerWithoutInstallationsHasNoEventsAndTheEventStoreIsNotQueried() {
        when(installationRepository.findLatestByContainer(CONTAINER)).thenReturn(Optional.empty());

        EventPage result = useCase.execute(CONTAINER, Optional.empty(), PAGE);

        assertTrue(result.events().isEmpty());
        assertEquals(false, result.hasMore());
        verify(eventRepository, never()).findCustodyEvents(any(), any(), any());
    }
}
