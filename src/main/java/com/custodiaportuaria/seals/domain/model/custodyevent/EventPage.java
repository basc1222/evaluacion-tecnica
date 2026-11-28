package com.custodiaportuaria.seals.domain.model.custodyevent;

import java.util.List;

/** One page of events plus a flag telling whether more pages exist (no total count is computed). */
public class EventPage {

    private final List<CustodyEvent> events;
    private final boolean hasMore;

    private EventPage(List<CustodyEvent> events, boolean hasMore) {
        this.events = events;
        this.hasMore = hasMore;
    }

    public static EventPage of(List<CustodyEvent> events, boolean hasMore) {
        return new EventPage(List.copyOf(events), hasMore);
    }

    public static EventPage empty() {
        return new EventPage(List.of(), false);
    }

    public List<CustodyEvent> events() {
        return events;
    }

    public boolean hasMore() {
        return hasMore;
    }
}
