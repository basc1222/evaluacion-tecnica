package com.custodiaportuaria.seals.domain.model.seal;

/** Constants match the external contract / seed data values. */
public enum SealStatus {
    DISPONIBLE,
    INSTALADO,
    RETIRADO,
    CON_NOVEDAD,
    ANULADO;

    /** Single-use seal: only an available one can be installed. */
    public boolean canBeInstalled() {
        return this == DISPONIBLE;
    }
}
