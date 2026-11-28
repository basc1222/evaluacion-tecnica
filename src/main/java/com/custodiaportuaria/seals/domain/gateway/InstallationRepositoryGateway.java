package com.custodiaportuaria.seals.domain.gateway;

import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.seal.Seal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InstallationRepositoryGateway {

    /** Active installations (not closed) of the container, most recent first. */
    List<Installation> findActiveByContainer(Container container);

    Optional<Installation> findLatestByContainer(Container container);

    /** Start of the current trip: first installation of the container with that declaration. */
    Optional<Instant> findFirstInstalledAtByContainerAndDeclaration(Container container, Declaration declaration);

    /** Installations whose PRECA notice is still PENDIENTE, oldest first. */
    List<Installation> findPendingPrecaNotices(int limit);

    /**
     * Atomically stores the seal status change, the new installation and its event.
     * @throws ConcurrentUpdateGatewayException if the seal changed since it was read
     */
    void registerInstallation(Seal seal, Installation installation, CustodyEvent event);

    /**
     * Atomically stores the seal status change, the closed installation and the RETIRO/NOVEDAD event.
     * @throws ConcurrentUpdateGatewayException if the seal changed since it was read
     */
    void registerClosure(Seal seal, Installation installation, CustodyEvent event);

    /** Atomically stores the PRECA status/radicado and the AVISO_RADICADO event. */
    void registerPrecaNotice(Installation installation, CustodyEvent event);
}
