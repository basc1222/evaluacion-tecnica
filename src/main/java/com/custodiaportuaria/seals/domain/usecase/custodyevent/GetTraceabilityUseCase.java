package com.custodiaportuaria.seals.domain.usecase.custodyevent;

import com.custodiaportuaria.seals.domain.gateway.CustodyEventRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.model.custodyevent.EventPage;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.DateRange;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.PageSpec;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;

import java.util.Optional;

/**
 * Traceability of a container. Always paginated. Without an explicit range it is limited to the
 * current trip: from the first installation of the latest declaration of the container. This is
 * the fix for the November 3 incident (unbounded history loaded in memory).
 */
public class GetTraceabilityUseCase {

    private final InstallationRepositoryGateway installationRepository;
    private final CustodyEventRepositoryGateway eventRepository;

    public GetTraceabilityUseCase(InstallationRepositoryGateway installationRepository,
                                  CustodyEventRepositoryGateway eventRepository) {
        this.installationRepository = installationRepository;
        this.eventRepository = eventRepository;
    }

    public EventPage execute(Container container, Optional<DateRange> explicitRange, PageSpec page) {
        Optional<DateRange> range = explicitRange.or(() -> currentTrip(container));
        return range.map(r -> eventRepository.findCustodyEvents(container, r, page)).orElseGet(EventPage::empty);
    }

    private Optional<DateRange> currentTrip(Container container) {
        return installationRepository.findLatestByContainer(container)
                .flatMap(latest -> installationRepository
                        .findFirstInstalledAtByContainerAndDeclaration(container, latest.declaration()))
                .map(DateRange::from);
    }
}
