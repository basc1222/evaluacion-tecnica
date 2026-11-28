package com.custodiaportuaria.seals.domain.gateway;

import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.EventPage;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.DateRange;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.PageSpec;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;

import java.time.Instant;
import java.util.Optional;

public interface CustodyEventRepositoryGateway {

    /** Append-only insert. */
    void save(CustodyEvent event);

    /** A RETIRO/NOVEDAD already stored for the same container, reported serial and operator timestamp. */
    Optional<CustodyEvent> findWithdrawalEvent(Container container, String reportedSerial, Instant occurredAt);

    /**
     * One page of custody events (never POSICION) inside the range, ordered by date.
     * Must never load more than one page.
     */
    EventPage findCustodyEvents(Container container, DateRange range, PageSpec page);
}
