package com.custodiaportuaria.seals.domain.model.installation.vob;

import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.InvalidDeclarationException;

import java.util.Objects;
import java.util.regex.Pattern;

/** Customs declaration code: DEX (export) or DIM (import), e.g. DEX-2026-118204. */
public final class Declaration {

    private static final Pattern FORMAT = Pattern.compile("^(DEX|DIM)-\\d{4}-\\d{6}$");

    private final String value;

    private Declaration(String value) {
        this.value = value;
    }

    public static Declaration of(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new InvalidDeclarationException(value);
        }
        return new Declaration(value);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Declaration other && value.equals(other.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
