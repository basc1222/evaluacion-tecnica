package com.custodiaportuaria.seals.domain.gateway;

import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;

import java.util.Optional;

public interface SealRepositoryGateway {

    Optional<Seal> findBySerial(Serial serial);
}
