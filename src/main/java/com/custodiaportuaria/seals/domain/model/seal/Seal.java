package com.custodiaportuaria.seals.domain.model.seal;

import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotInstallableException;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotWithdrawableException;

public class Seal {

    private final Serial serial;
    private final SealType type;
    private SealStatus status;

    private Seal(Serial serial, SealType type, SealStatus status) {
        this.serial = serial;
        this.type = type;
        this.status = status;
    }

    /** New seal: always starts DISPONIBLE and the type is derived from the serial prefix. */
    public static Seal initNew(Serial serial) {
        return new Seal(serial, serial.type(), SealStatus.DISPONIBLE);
    }

    /** Seal rebuilt from persistence: keeps the stored status. */
    public static Seal initLoaded(Serial serial, SealType type, SealStatus status) {
        return new Seal(serial, type, status);
    }

    /** Only a DISPONIBLE seal can be installed. */
    public void install() {
        if (!status.canBeInstalled()) {
            throw new SealNotInstallableException(serial.value());
        }
        this.status = SealStatus.INSTALADO;
    }

    /** Normal withdrawal: only an INSTALADO seal can become RETIRADO. */
    public void withdraw() {
        if (status != SealStatus.INSTALADO) {
            throw new SealNotWithdrawableException(serial.value());
        }
        this.status = SealStatus.RETIRADO;
    }

    /** Novelty: never throws, a novelty must always be recordable. */
    public void markWithIssue() {
        this.status = SealStatus.CON_NOVEDAD;
    }

    public Serial serial() {
        return serial;
    }

    public SealType type() {
        return type;
    }

    public SealStatus status() {
        return status;
    }
}
