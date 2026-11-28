package com.custodiaportuaria.seals.domain.usecase.installation;

import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.PrecaGateway;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.PrecaNoticeStatus;

import java.time.Clock;

/**
 * Files the PRECA notice of an installation. PRECA does not deduplicate, so it ALWAYS asks first
 * (GET) and only posts when no radicado exists yet. Failures of the gateway propagate: the caller
 * (worker) decides about retries, and every retry starts again with the GET.
 */
public class SendPrecaNoticeUseCase {

    private final PrecaGateway precaGateway;
    private final InstallationRepositoryGateway installationRepository;
    private final Clock clock;

    public SendPrecaNoticeUseCase(PrecaGateway precaGateway, InstallationRepositoryGateway installationRepository,
                                  Clock clock) {
        this.precaGateway = precaGateway;
        this.installationRepository = installationRepository;
        this.clock = clock;
    }

    public void execute(Installation installation) {
        if (installation.precaNotice() == PrecaNoticeStatus.RADICADO) {
            return;
        }
        String radicado = precaGateway.findRadicado(installation.declaration(), installation.serial())
                .orElseGet(() -> precaGateway.submitNotice(installation));
        installation.markPrecaNoticeFiled(radicado);
        CustodyEvent event = CustodyEvent.initNew(CustodyEventType.AVISO_RADICADO, installation.serial(),
                installation.serial().value(), installation.container(), clock.instant(), installation.port(),
                "Aviso a PRECA radicado con el número " + radicado);
        installationRepository.registerPrecaNotice(installation, event);
    }
}
