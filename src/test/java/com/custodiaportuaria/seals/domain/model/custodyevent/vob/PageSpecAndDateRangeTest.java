package com.custodiaportuaria.seals.domain.model.custodyevent.vob;

import com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions.InvalidDateRangeException;
import com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions.InvalidPageNumberException;
import com.custodiaportuaria.seals.domain.usecase.custodyevent.exceptions.InvalidPageSizeException;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PageSpecAndDateRangeTest {

    @Test
    void validPageSpec() {
        PageSpec spec = PageSpec.of(2, PageSpec.MAX_SIZE);

        assertEquals(2, spec.page());
        assertEquals(200, spec.size());
    }

    @Test
    void negativePageIsRejected() {
        InvalidPageNumberException ex = assertThrows(InvalidPageNumberException.class, () -> PageSpec.of(-1, 10));

        assertEquals("Número de página inválido: -1. Debe ser 0 o mayor", ex.getMessage());
    }

    @Test
    void sizeOutsideOneToMaxIsRejected() {
        assertThrows(InvalidPageSizeException.class, () -> PageSpec.of(0, 0));
        InvalidPageSizeException ex = assertThrows(InvalidPageSizeException.class, () -> PageSpec.of(0, 201));
        assertEquals("Tamaño de página inválido: 201. Debe estar entre 1 y 200", ex.getMessage());
    }

    @Test
    void validDateRange() {
        Instant from = Instant.parse("2026-11-01T00:00:00Z");

        assertEquals(from, DateRange.of(from, from).from());
        assertEquals(from, DateRange.from(from).from());
    }

    @Test
    void invertedOrMissingDatesAreRejected() {
        Instant a = Instant.parse("2026-11-01T00:00:00Z");
        Instant b = Instant.parse("2026-11-02T00:00:00Z");

        InvalidDateRangeException ex = assertThrows(InvalidDateRangeException.class, () -> DateRange.of(b, a));
        assertEquals("Rango de fechas inválido: 'desde' debe ser anterior o igual a 'hasta'", ex.getMessage());
        assertThrows(RequiredFieldException.class, () -> DateRange.of(null, a));
        assertThrows(RequiredFieldException.class, () -> DateRange.of(a, null));
    }
}
