package com.custodiaportuaria.seals.infrastructure.perf;

import com.custodiaportuaria.seals.domain.model.custodyevent.EventPage;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent.CustodyEventEntity;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent.CustodyEventJpaRepository;
import com.custodiaportuaria.seals.infrastructure.entrypoints.rest.container.ContainerRestMapper;
import com.custodiaportuaria.seals.infrastructure.entrypoints.rest.container.TraceabilityResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Only for the "perf" profile. It re-creates the behavior that caused the November 3 incident
 * (whole history loaded in memory, no pagination) so that perf/run.sh can measure "before" vs "after".
 * It does not exist in a normal run.
 */
@RestController
@Profile("perf")
public class LegacyTraceabilityPerfController {

    private final CustodyEventJpaRepository eventJpa;

    public LegacyTraceabilityPerfController(CustodyEventJpaRepository eventJpa) {
        this.eventJpa = eventJpa;
    }

    @GetMapping("/perf/legacy/contenedores/{numero}/trazabilidad")
    public TraceabilityResponse unboundedTraceability(@PathVariable("numero") String number) {
        Container container = Container.of(number);
        var all = eventJpa.findByContainerOrderByOccurredAtAsc(container.value()).stream()
                .map(CustodyEventEntity::toDomain).toList();
        return ContainerRestMapper.toResponse(container, EventPage.of(all, false));
    }
}
