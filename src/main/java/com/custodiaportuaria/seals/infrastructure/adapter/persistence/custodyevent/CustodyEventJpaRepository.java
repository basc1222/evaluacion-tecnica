package com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent;

import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CustodyEventJpaRepository extends JpaRepository<CustodyEventEntity, String> {

    /** Slice: fetches one extra row to know if there is a next page, without a count query. */
    Slice<CustodyEventEntity> findByContainerAndTypeInAndOccurredAtBetween(String container,
                                                                          Collection<CustodyEventType> types,
                                                                          Instant from, Instant to,
                                                                          Pageable pageable);

    Optional<CustodyEventEntity> findFirstByContainerAndReportedSerialAndOccurredAtAndTypeIn(
            String container, String reportedSerial, Instant occurredAt, Collection<CustodyEventType> types);

    /** Only used by the perf profile to reproduce the legacy unbounded behavior. */
    List<CustodyEventEntity> findByContainerOrderByOccurredAtAsc(String container);
}
