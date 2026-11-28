package com.custodiaportuaria.seals.domain.model.installation.vob;

import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.InvalidContainerException;

import java.util.Objects;
import java.util.regex.Pattern;

/** Format only; the ISO 6346 check digit is NOT verified (see DECISIONES.md). */
public final class Container {

    private static final Pattern FORMAT = Pattern.compile("^[A-Z]{4}\\d{7}$");

    private final String value;

    private Container(String value) {
        this.value = value;
    }

    public static Container of(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new InvalidContainerException(value);
        }
        return new Container(value);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Container other && value.equals(other.value);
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
