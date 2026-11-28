package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.installation;

import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.installation.vob.Driver;
import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;

/** DTO <-> domain. Every VO validates in of(), so invalid data fails before the use case is reached. */
public final class InstallationRestMapper {

    private InstallationRestMapper() {
    }

    public static Installation toDomain(InstallationRequest request) {
        return Installation.initNew(
                Serial.of(request.serial()),
                Container.of(request.container()),
                Declaration.of(request.declaration()),
                request.port(),
                request.dateTime().toInstant(),
                request.operatorId(),
                request.plate(),
                Driver.of(request.driver().cedula(), request.driver().name(), request.driver().phone()));
    }

    /** Right after a successful installation the seal is INSTALADO by definition. */
    public static InstallationResponse toResponse(Installation installation) {
        return new InstallationResponse(
                installation.installationId(),
                installation.serial().value(),
                installation.container().value(),
                SealStatus.INSTALADO.name(),
                installation.precaNotice().name(),
                installation.radicado().orElse(null));
    }
}
