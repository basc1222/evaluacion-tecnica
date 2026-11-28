package com.custodiaportuaria.seals.infrastructure.adapter.persistence.installation;

import com.custodiaportuaria.seals.domain.model.installation.PrecaNoticeStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InstallationJpaRepository extends JpaRepository<InstallationEntity, String> {

    List<InstallationEntity> findByContainerAndClosedAtIsNullOrderByInstalledAtDesc(String container);

    Optional<InstallationEntity> findFirstByContainerOrderByInstalledAtDesc(String container);

    @Query("select min(i.installedAt) from InstallationEntity i where i.container = :container and i.declaration = :declaration")
    Optional<Instant> findFirstInstalledAt(@Param("container") String container,
                                           @Param("declaration") String declaration);

    List<InstallationEntity> findByPrecaNoticeOrderByInstalledAtAsc(PrecaNoticeStatus status, Pageable pageable);

    /** Closes only if it is still open. Returns updated rows (0 = somebody closed it first). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update InstallationEntity i set i.closedAt = :closedAt where i.installationId = :id and i.closedAt is null")
    int closeIfOpen(@Param("id") String id, @Param("closedAt") Instant closedAt);

    /** Files the notice only if it is still PENDIENTE. Returns updated rows. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update InstallationEntity i set i.precaNotice = :filed, i.radicado = :radicado "
            + "where i.installationId = :id and i.precaNotice = :pending")
    int fileIfPending(@Param("id") String id, @Param("radicado") String radicado,
                      @Param("filed") PrecaNoticeStatus filed, @Param("pending") PrecaNoticeStatus pending);
}
