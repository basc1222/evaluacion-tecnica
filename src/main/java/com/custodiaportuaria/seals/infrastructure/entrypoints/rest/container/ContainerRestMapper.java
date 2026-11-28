package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.container;

import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.custodyevent.EventPage;
import com.custodiaportuaria.seals.domain.model.custodyevent.PhysicalState;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.DateRange;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;

import java.time.Instant;
import java.util.Optional;

public final class ContainerRestMapper {

    private ContainerRestMapper() {
    }

    public static PhysicalState toPhysicalState(WithdrawalRequest request) {
        return PhysicalState.valueOf(request.physicalState());
    }

    public static WithdrawalResponse toResponse(Container container, CustodyEvent event) {
        String result = event.type() == CustodyEventType.RETIRO ? "RETIRADO" : "NOVEDAD";
        return new WithdrawalResponse(container.value(), event.reportedSerial(), result, event.eventId());
    }

    /** No range: current trip (default). Both bounds: explicit historical range. Only one: 422. */
    public static Optional<DateRange> toRange(Instant from, Instant to) {
        if (from == null && to == null) {
            return Optional.empty();
        }
        return Optional.of(DateRange.of(from, to));
    }

    public static TraceabilityResponse toResponse(Container container, EventPage page) {
        return new TraceabilityResponse(container.value(), page.events().stream()
                .map(e -> new TraceabilityResponse.EventResponse(e.eventId(), e.type().name(), e.reportedSerial(),
                        e.occurredAt().toString(), e.port(), e.detail()))
                .toList());
    }
}
