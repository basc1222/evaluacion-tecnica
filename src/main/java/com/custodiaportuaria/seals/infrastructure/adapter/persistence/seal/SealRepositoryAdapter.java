package com.custodiaportuaria.seals.infrastructure.adapter.persistence.seal;

import com.custodiaportuaria.seals.domain.gateway.SealRepositoryGateway;
import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class SealRepositoryAdapter implements SealRepositoryGateway {

    private final SealJpaRepository jpaRepository;

    public SealRepositoryAdapter(SealJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<Seal> findBySerial(Serial serial) {
        return jpaRepository.findById(serial.value()).map(SealEntity::toDomain);
    }
}
