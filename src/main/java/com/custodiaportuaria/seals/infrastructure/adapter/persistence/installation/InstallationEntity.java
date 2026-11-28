package com.custodiaportuaria.seals.infrastructure.adapter.persistence.installation;

import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.PrecaNoticeStatus;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.installation.vob.Driver;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** Driver columns hold sensitive data: in a real database they must be encrypted at rest (see RIESGOS.md). */
@Entity
@Table(name = "installation", indexes = {
        @Index(name = "idx_installation_container", columnList = "container, installedAt"),
        @Index(name = "idx_installation_preca", columnList = "precaNotice, installedAt")
})
public class InstallationEntity {

    @Id
    @Column(length = 40)
    private String installationId;

    @Column(nullable = false, length = 20)
    private String serial;

    @Column(nullable = false, length = 11)
    private String container;

    @Column(nullable = false, length = 20)
    private String declaration;

    @Column(nullable = false, length = 20)
    private String port;

    @Column(nullable = false)
    private Instant installedAt;

    @Column(nullable = false, length = 40)
    private String operatorId;

    @Column(nullable = false, length = 20)
    private String plate;

    @Column(nullable = false, length = 20)
    private String driverCedula;

    @Column(nullable = false, length = 120)
    private String driverName;

    @Column(nullable = false, length = 20)
    private String driverPhone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private PrecaNoticeStatus precaNotice;

    @Column(length = 60)
    private String radicado;

    private Instant closedAt;

    protected InstallationEntity() {
    }

    public static InstallationEntity from(Installation installation) {
        InstallationEntity entity = new InstallationEntity();
        entity.installationId = installation.installationId();
        entity.serial = installation.serial().value();
        entity.container = installation.container().value();
        entity.declaration = installation.declaration().value();
        entity.port = installation.port();
        entity.installedAt = installation.installedAt();
        entity.operatorId = installation.operatorId();
        entity.plate = installation.plate();
        entity.driverCedula = installation.driver().cedula();
        entity.driverName = installation.driver().name();
        entity.driverPhone = installation.driver().phone();
        entity.precaNotice = installation.precaNotice();
        entity.radicado = installation.radicado().orElse(null);
        entity.closedAt = installation.closedAt().orElse(null);
        return entity;
    }

    public Installation toDomain() {
        return Installation.initLoaded(installationId, Serial.of(serial), Container.of(container),
                Declaration.of(declaration), port, installedAt, operatorId, plate,
                Driver.of(driverCedula, driverName, driverPhone), precaNotice, radicado, closedAt);
    }
}
