package com.custodiaportuaria.seals.infrastructure.adapter.persistence.seal;

import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SealJpaRepository extends JpaRepository<SealEntity, String> {

    /** Compare-and-set: changes the status only if it still has the expected value. Returns updated rows. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update SealEntity s set s.status = :newStatus where s.serial = :serial and s.status = :expected")
    int updateStatusIfCurrent(@Param("serial") String serial, @Param("newStatus") SealStatus newStatus,
                              @Param("expected") SealStatus expected);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update SealEntity s set s.status = :newStatus where s.serial = :serial")
    int updateStatus(@Param("serial") String serial, @Param("newStatus") SealStatus newStatus);
}
