package com.custodiaportuaria.seals.domain.usecase.installation;

import com.custodiaportuaria.seals.domain.gateway.ConcurrentUpdateGatewayException;
import com.custodiaportuaria.seals.domain.gateway.CustodyEventRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.SealRepositoryGateway;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEventType;
import com.custodiaportuaria.seals.domain.model.custodyevent.PhysicalState;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import com.custodiaportuaria.seals.domain.usecase.exceptions.RequiredFieldException;
import com.custodiaportuaria.seals.domain.usecase.seal.exceptions.SealNotFoundException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Withdrawal of the seal of a container.
 *
 * <p>CRITICAL BUSINESS RULE: a novelty is NEVER lost or discarded (the authority sanctions lost
 * novelties). Anything that is not a clean withdrawal is recorded as a NOVEDAD with exactly what the
 * operator reported. The content of reportedSerial never causes a rejection.
 */
public class WithdrawSealUseCase {

    private final SealRepositoryGateway sealRepository;
    private final InstallationRepositoryGateway installationRepository;
    private final CustodyEventRepositoryGateway eventRepository;

    public WithdrawSealUseCase(SealRepositoryGateway sealRepository,
                               InstallationRepositoryGateway installationRepository,
                               CustodyEventRepositoryGateway eventRepository) {
        this.sealRepository = sealRepository;
        this.installationRepository = installationRepository;
        this.eventRepository = eventRepository;
    }

    /** On a concurrent update of the seal it re-reads once, so the novelty is still recorded. */
    public CustodyEvent execute(Container container, String reportedSerial, PhysicalState physicalState,
                                Instant occurredAt, String operatorId, String port) {
        try {
            return process(container, reportedSerial, physicalState, occurredAt, operatorId, port);
        } catch (ConcurrentUpdateGatewayException e) {
            return process(container, reportedSerial, physicalState, occurredAt, operatorId, port);
        }
    }

    private CustodyEvent process(Container container, String reportedSerial, PhysicalState physicalState,
                                 Instant occurredAt, String operatorId, String port) {
        if (physicalState == null) {
            throw new RequiredFieldException("estado_fisico");
        }
        if (operatorId == null || operatorId.isBlank()) {
            throw new RequiredFieldException("operario_id");
        }

        // A retry of the terminal (same container, serial and timestamp) must not create a false novelty.
        Optional<CustodyEvent> alreadyRecorded =
                eventRepository.findWithdrawalEvent(container, reportedSerial, occurredAt);
        if (alreadyRecorded.isPresent()) {
            return alreadyRecorded.get();
        }

        // A container may carry several seals: prefer the one that was read, else the most recent one.
        List<Installation> active = installationRepository.findActiveByContainer(container);
        Optional<Installation> matching = active.stream()
                .filter(i -> i.serial().value().equals(reportedSerial))
                .findFirst();
        Optional<Installation> target = matching.or(() -> active.stream().findFirst());

        if (target.isEmpty()) {
            CustodyEvent novelty = CustodyEvent.initNew(CustodyEventType.NOVEDAD, null, reportedSerial,
                    container, occurredAt, port, noveltyDetail(physicalState, reportedSerial, null, operatorId));
            eventRepository.save(novelty);
            return novelty;
        }

        Installation installation = target.get();
        Seal seal = sealRepository.findBySerial(installation.serial())
                .orElseThrow(() -> new SealNotFoundException(installation.serial().value()));

        boolean cleanWithdrawal = matching.isPresent()
                && physicalState == PhysicalState.INTACTO
                && seal.status() == SealStatus.INSTALADO;

        CustodyEvent event;
        if (cleanWithdrawal) {
            seal.withdraw();
            event = CustodyEvent.initNew(CustodyEventType.RETIRO, installation.serial(), reportedSerial,
                    container, occurredAt, port, "Precinto retirado en estado INTACTO, operario " + operatorId);
        } else {
            seal.markWithIssue();
            event = CustodyEvent.initNew(CustodyEventType.NOVEDAD, installation.serial(), reportedSerial,
                    container, occurredAt, port,
                    noveltyDetail(physicalState, reportedSerial, installation.serial().value(), operatorId));
        }
        installation.close(occurredAt);
        installationRepository.registerClosure(seal, installation, event);
        return event;
    }

    private static String noveltyDetail(PhysicalState state, String reportedSerial, String installedSerial,
                                        String operatorId) {
        return "Novedad: serial leído " + reportedSerial + ", estado físico " + state
                + ", precinto instalado " + (installedSerial == null ? "ninguno" : installedSerial)
                + ", operario " + operatorId;
    }
}
