package com.custodiaportuaria.seals.domain.model.custodyevent.vob;

import com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions.InvalidDateRangeException;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;

import java.time.Instant;
import java.util.Objects;

/** Inclusive date range used to bound the traceability query. */
public final class DateRange {

    private static final Instant FAR_FUTURE = Instant.parse("2200-01-01T00:00:00Z");

    private final Instant from;
    private final Instant to;

    private DateRange(Instant from, Instant to) {
        this.from = from;
        this.to = to;
    }

    public static DateRange of(Instant from, Instant to) {
        if (from == null) {
            throw new RequiredFieldException("desde");
        }
        if (to == null) {
            throw new RequiredFieldException("hasta");
        }
        if (from.isAfter(to)) {
            throw new InvalidDateRangeException();
        }
        return new DateRange(from, to);
    }

    /** From an instant onwards (used for the current trip). */
    public static DateRange from(Instant from) {
        return of(from, FAR_FUTURE);
    }

    public Instant from() {
        return from;
    }

    public Instant to() {
        return to;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DateRange other && from.equals(other.from) && to.equals(other.to);
    }

    @Override
    public int hashCode() {
        return Objects.hash(from, to);
    }
}
