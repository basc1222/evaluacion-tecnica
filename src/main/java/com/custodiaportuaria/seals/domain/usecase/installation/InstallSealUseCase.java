package com.custodiaportuaria.seals.domain.usecase.installation;

import com.custodiaportuaria.seals.domain.gateway.ConcurrentUpdateGatewayException;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.SealRepositoryGateway;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.usecase.installation.exceptions.ContainerDeclarationConflictException;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotInstallableException;

public class InstallSealUseCase {

    private final SealRepositoryGateway sealRepository;
    private final InstallationRepositoryGateway installationRepository;

    public InstallSealUseCase(SealRepositoryGateway sealRepository,
                              InstallationRepositoryGateway installationRepository) {
        this.sealRepository = sealRepository;
        this.installationRepository = installationRepository;
    }

    /**
     * A missing seal and a seal that is not DISPONIBLE are deliberately reported with the same
     * exception (same 409 in the contract). A concurrent change of the seal means somebody else
     * installed it first, so it is also "not installable".
     */
    public Installation execute(Installation installation) {
        try {
            String serial = installation.serial().value();
            Seal seal = sealRepository.findBySerial(installation.serial())
                    .orElseThrow(() -> new SealNotInstallableException(serial));
            seal.install();

            boolean otherDeclarationActive = installationRepository.findActiveByContainer(installation.container())
                    .stream()
                    .anyMatch(active -> !active.declaration().equals(installation.declaration()));
            if (otherDeclarationActive) {
                throw new ContainerDeclarationConflictException(installation.container().value());
            }

            CustodyEvent event = CustodyEvent.initNew(CustodyEventType.INSTALACION, installation.serial(), serial,
                    installation.container(), installation.installedAt(), installation.port(),
                    "Precinto instalado con la declaración " + installation.declaration().value());
            installationRepository.registerInstallation(seal, installation, event);
            return installation;
        } catch (ConcurrentUpdateGatewayException e) {
            throw new SealNotInstallableException(installation.serial().value());
        }
    }
}
