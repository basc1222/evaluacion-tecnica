package com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent;

import com.custodiaportuaria.seals.domain.gateway.CustodyEventRepositoryGateway;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.custodyevent.EventPage;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.DateRange;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.PageSpec;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class CustodyEventRepositoryAdapter implements CustodyEventRepositoryGateway {

    /** Position events are high volume and never part of the traceability response. */
    private static final List<CustodyEventType> CUSTODY_TYPES = List.of(
            CustodyEventType.INSTALACION, CustodyEventType.AVISO_RADICADO,
            CustodyEventType.RETIRO, CustodyEventType.NOVEDAD);

    private static final List<CustodyEventType> WITHDRAWAL_TYPES = List.of(
            CustodyEventType.RETIRO, CustodyEventType.NOVEDAD);

    private final CustodyEventJpaRepository jpaRepository;

    public CustodyEventRepositoryAdapter(CustodyEventJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public void save(CustodyEvent event) {
        jpaRepository.save(CustodyEventEntity.from(event));
    }

    @Override
    public Optional<CustodyEvent> findWithdrawalEvent(Container container, String reportedSerial,
                                                      Instant occurredAt) {
        return jpaRepository.findFirstByContainerAndReportedSerialAndOccurredAtAndTypeIn(
                        container.value(), reportedSerial, occurredAt, WITHDRAWAL_TYPES)
                .map(CustodyEventEntity::toDomain);
    }

    @Override
    public EventPage findCustodyEvents(Container container, DateRange range, PageSpec page) {
        PageRequest request = PageRequest.of(page.page(), page.size(), Sort.by("occurredAt", "eventId"));
        Slice<CustodyEventEntity> slice = jpaRepository.findByContainerAndTypeInAndOccurredAtBetween(
                container.value(), CUSTODY_TYPES, range.from(), range.to(), request);
        return EventPage.of(slice.getContent().stream().map(CustodyEventEntity::toDomain).toList(), slice.hasNext());
    }
}
