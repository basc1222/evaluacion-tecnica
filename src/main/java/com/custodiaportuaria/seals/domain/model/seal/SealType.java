package com.custodiaportuaria.seals.domain.model.seal;

/** Constants match the external contract / seed data values. */
public enum SealType {
    MECANICO("PM-"),
    ELECTRONICO("PE-");

    private final String prefix;

    SealType(String prefix) {
        this.prefix = prefix;
    }

    public String prefix() {
        return prefix;
    }

    public static SealType fromSerial(String serial) {
        return serial.startsWith(MECANICO.prefix) ? MECANICO : ELECTRONICO;
    }
}
