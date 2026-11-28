package com.custodiaportuaria.seals.domain.model.seal.vob;

import com.custodiaportuaria.seals.domain.model.seal.SealType;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.InvalidSerialException;

import java.util.Objects;
import java.util.regex.Pattern;

public final class Serial {

    private static final Pattern FORMAT = Pattern.compile("^(PM|PE)-\\d{7}$");

    private final String value;

    private Serial(String value) {
        this.value = value;
    }

    public static Serial of(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new InvalidSerialException(value);
        }
        return new Serial(value);
    }

    public String value() {
        return value;
    }

    public SealType type() {
        return SealType.fromSerial(value);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Serial other && value.equals(other.value);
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
