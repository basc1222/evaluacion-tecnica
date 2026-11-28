package com.custodiaportuaria.seals.domain.model.custodyevent;

/**
 * Constants match the external contract values (tipo).
 * POSICION (electronic seals, every 5 min) is part of the event model but is NOT written by this
 * service and is never returned by the traceability endpoint (it is high volume, see INCIDENTE.md).
 */
public enum CustodyEventType {
    INSTALACION,
    AVISO_RADICADO,
    RETIRO,
    NOVEDAD,
    POSICION
}
