package com.custodiaportuaria.seals.domain.model.installation.vob;

import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;
import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.InvalidCedulaException;

import java.util.regex.Pattern;

/**
 * Driver personal data. Sensitive: only used for the PRECA notice. Outside that payload the cedula
 * must be shown masked, and none of these values may be logged (toString does not expose them).
 */
public final class Driver {

    private static final Pattern CEDULA_FORMAT = Pattern.compile("^\\d{6,12}$");

    private final String cedula;
    private final String name;
    private final String phone;

    private Driver(String cedula, String name, String phone) {
        this.cedula = cedula;
        this.name = name;
        this.phone = phone;
    }

    public static Driver of(String cedula, String name, String phone) {
        if (cedula == null || cedula.isBlank()) {
            throw new RequiredFieldException("conductor.cedula");
        }
        if (!CEDULA_FORMAT.matcher(cedula).matches()) {
            throw new InvalidCedulaException();
        }
        if (name == null || name.isBlank()) {
            throw new RequiredFieldException("conductor.nombre");
        }
        if (phone == null || phone.isBlank()) {
            throw new RequiredFieldException("conductor.celular");
        }
        return new Driver(cedula, name, phone);
    }

    public String cedula() {
        return cedula;
    }

    public String name() {
        return name;
    }

    public String phone() {
        return phone;
    }

    /** Only the last 4 digits are visible, e.g. ******7781. */
    public String maskedCedula() {
        return "*".repeat(cedula.length() - 4) + cedula.substring(cedula.length() - 4);
    }

    @Override
    public String toString() {
        return "Driver[cedula=" + maskedCedula() + "]";
    }
}
