package com.custodiaportuaria.seals.domain.model.custodyevent.vob;

import com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions.InvalidPageNumberException;
import com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions.InvalidPageSizeException;

import java.util.Objects;

/** Page request. The size is capped so a single request can never load an unbounded history. */
public final class PageSpec {

    public static final int DEFAULT_SIZE = 50;
    public static final int MAX_SIZE = 200;

    private final int page;
    private final int size;

    private PageSpec(int page, int size) {
        this.page = page;
        this.size = size;
    }

    public static PageSpec of(int page, int size) {
        if (page < 0) {
            throw new InvalidPageNumberException(page);
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidPageSizeException(size);
        }
        return new PageSpec(page, size);
    }

    public int page() {
        return page;
    }

    public int size() {
        return size;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PageSpec other && page == other.page && size == other.size;
    }

    @Override
    public int hashCode() {
        return Objects.hash(page, size);
    }
}
