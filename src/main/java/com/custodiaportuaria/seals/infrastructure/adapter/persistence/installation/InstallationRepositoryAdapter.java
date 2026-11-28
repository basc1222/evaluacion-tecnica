package com.custodiaportuaria.seals.infrastructure.adapter.persistence.installation;

import com.custodiaportuaria.seals.domain.gateway.ConcurrentUpdateGatewayException;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.PersistenceGatewayException;
import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.PrecaNoticeStatus;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent.CustodyEventEntity;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.custodyevent.CustodyEventJpaRepository;
import com.custodiaportuaria.seals.infrastructure.adapter.persistence.seal.SealJpaRepository;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * The register* methods are the atomic units of work (seal + installation + event in ONE transaction).
 * Concurrency is detected with compare-and-set updates: 0 updated rows means somebody else won.
 */
@Repository
public class InstallationRepositoryAdapter implements InstallationRepositoryGateway {

    private final InstallationJpaRepository installationJpa;
    private final SealJpaRepository sealJpa;
    private final CustodyEventJpaRepository eventJpa;

    public InstallationRepositoryAdapter(InstallationJpaRepository installationJpa, SealJpaRepository sealJpa,
                                         CustodyEventJpaRepository eventJpa) {
        this.installationJpa = installationJpa;
        this.sealJpa = sealJpa;
        this.eventJpa = eventJpa;
    }

    @Override
    public List<Installation> findActiveByContainer(Container container) {
        return installationJpa.findByContainerAndClosedAtIsNullOrderByInstalledAtDesc(container.value()).stream()
                .map(InstallationEntity::toDomain).toList();
    }

    @Override
    public Optional<Installation> findLatestByContainer(Container container) {
        return installationJpa.findFirstByContainerOrderByInstalledAtDesc(container.value())
                .map(InstallationEntity::toDomain);
    }

    @Override
    public Optional<Instant> findFirstInstalledAtByContainerAndDeclaration(Container container,
                                                                           Declaration declaration) {
        return installationJpa.findFirstInstalledAt(container.value(), declaration.value());
    }

    @Override
    public List<Installation> findPendingPrecaNotices(int limit) {
        return installationJpa.findByPrecaNoticeOrderByInstalledAtAsc(PrecaNoticeStatus.PENDIENTE,
                PageRequest.of(0, limit)).stream().map(InstallationEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public void registerInstallation(Seal seal, Installation installation, CustodyEvent event) {
        try {
            int updated = sealJpa.updateStatusIfCurrent(seal.serial().value(), SealStatus.INSTALADO,
                    SealStatus.DISPONIBLE);
            if (updated == 0) {
                throw concurrent(seal);
            }
            installationJpa.save(InstallationEntity.from(installation));
            eventJpa.save(CustodyEventEntity.from(event));
        } catch (DataAccessException e) {
            throw new PersistenceGatewayException(e);
        }
    }

    @Override
    @Transactional
    public void registerClosure(Seal seal, Installation installation, CustodyEvent event) {
        try {
            int closed = installationJpa.closeIfOpen(installation.installationId(),
                    installation.closedAt().orElseThrow());
            if (closed == 0) {
                throw concurrent(seal);
            }
            // A clean withdrawal is compare-and-set (INSTALADO -> RETIRADO); a novelty is always applied.
            int updated = seal.status() == SealStatus.RETIRADO
                    ? sealJpa.updateStatusIfCurrent(seal.serial().value(), SealStatus.RETIRADO, SealStatus.INSTALADO)
                    : sealJpa.updateStatus(seal.serial().value(), seal.status());
            if (updated == 0) {
                throw concurrent(seal);
            }
            eventJpa.save(CustodyEventEntity.from(event));
        } catch (DataAccessException e) {
            throw new PersistenceGatewayException(e);
        }
    }

    @Override
    @Transactional
    public void registerPrecaNotice(Installation installation, CustodyEvent event) {
        try {
            int updated = installationJpa.fileIfPending(installation.installationId(),
                    installation.radicado().orElseThrow(), PrecaNoticeStatus.RADICADO, PrecaNoticeStatus.PENDIENTE);
            if (updated == 0) {
                return;
            }
            eventJpa.save(CustodyEventEntity.from(event));
        } catch (DataAccessException e) {
            throw new PersistenceGatewayException(e);
        }
    }

    private static ConcurrentUpdateGatewayException concurrent(Seal seal) {
        return new ConcurrentUpdateGatewayException(seal.serial().value(),
                new IllegalStateException("Conditional update affected 0 rows"));
    }
}
