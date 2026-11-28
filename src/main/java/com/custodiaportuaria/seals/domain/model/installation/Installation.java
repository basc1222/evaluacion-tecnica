package com.custodiaportuaria.seals.domain.model.installation;

import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.installation.vob.Driver;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Installation of a seal on a container. The rule "a container travels with a single active
 * declaration at a time" is NOT checked here: it needs other installations and lives in the use case.
 */
public class Installation {

    private final String installationId;
    private final Serial serial;
    private final Container container;
    private final Declaration declaration;
    private final String port;
    private final Instant installedAt;
    private final String operatorId;
    private final String plate;
    private final Driver driver;
    private final PrecaNoticeStatus precaNotice;
    private final String radicado;

    private Installation(String installationId, Serial serial, Container container, Declaration declaration,
                         String port, Instant installedAt, String operatorId, String plate, Driver driver,
                         PrecaNoticeStatus precaNotice, String radicado) {
        this.installationId = installationId;
        this.serial = serial;
        this.container = container;
        this.declaration = declaration;
        this.port = port;
        this.installedAt = installedAt;
        this.operatorId = operatorId;
        this.plate = plate;
        this.driver = driver;
        this.precaNotice = precaNotice;
        this.radicado = radicado;
    }

    /** New installation: generated id, PRECA notice PENDIENTE and no radicado yet. */
    public static Installation initNew(Serial serial, Container container, Declaration declaration, String port,
                                       Instant installedAt, String operatorId, String plate, Driver driver) {
        requireNotNull(serial, "serial");
        requireNotNull(container, "contenedor");
        requireNotNull(declaration, "declaracion");
        requireText(port, "puerto");
        requireNotNull(installedAt, "fecha_hora");
        requireText(operatorId, "operario_id");
        requireText(plate, "placa");
        requireNotNull(driver, "conductor");
        return new Installation(UUID.randomUUID().toString(), serial, container, declaration, port, installedAt,
                operatorId, plate, driver, PrecaNoticeStatus.PENDIENTE, null);
    }

    /** Installation rebuilt from persistence: keeps stored id, PRECA status and radicado (may be null). */
    public static Installation initLoaded(String installationId, Serial serial, Container container,
                                          Declaration declaration, String port, Instant installedAt,
                                          String operatorId, String plate, Driver driver,
                                          PrecaNoticeStatus precaNotice, String radicado) {
        return new Installation(installationId, serial, container, declaration, port, installedAt, operatorId,
                plate, driver, precaNotice, radicado);
    }

    private static void requireNotNull(Object value, String fieldName) {
        if (value == null) {
            throw new RequiredFieldException(fieldName);
        }
    }

    private static void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new RequiredFieldException(fieldName);
        }
    }

    public String installationId() {
        return installationId;
    }

    public Serial serial() {
        return serial;
    }

    public Container container() {
        return container;
    }

    public Declaration declaration() {
        return declaration;
    }

    public String port() {
        return port;
    }

    public Instant installedAt() {
        return installedAt;
    }

    public String operatorId() {
        return operatorId;
    }

    public String plate() {
        return plate;
    }

    public Driver driver() {
        return driver;
    }

    public PrecaNoticeStatus precaNotice() {
        return precaNotice;
    }

    public Optional<String> radicado() {
        return Optional.ofNullable(radicado);
    }
}
