package com.custodiaportuaria.seals.domain.gateway;

import com.custodiaportuaria.seals.domain.model.installation.Installation;
import com.custodiaportuaria.seals.domain.model.installation.vob.Declaration;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;

import java.util.Optional;

public interface PrecaGateway {

    /** Radicado already registered in PRECA for this declaration and serial, if any. */
    Optional<String> findRadicado(Declaration declaration, Serial serial);

    /** Sends the notice and returns the new radicado. */
    String submitNotice(Installation installation);
}
