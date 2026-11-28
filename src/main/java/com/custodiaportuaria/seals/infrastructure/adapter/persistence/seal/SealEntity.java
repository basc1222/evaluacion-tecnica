package com.custodiaportuaria.seals.infrastructure.adapter.persistence.seal;

import com.custodiaportuaria.seals.domain.model.seal.Seal;
import com.custodiaportuaria.seals.domain.model.seal.SealStatus;
import com.custodiaportuaria.seals.domain.model.seal.SealType;
import com.custodiaportuaria.seals.domain.model.seal.vob.Serial;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "seal")
public class SealEntity {

    @Id
    @Column(length = 20)
    private String serial;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SealType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SealStatus status;

    protected SealEntity() {
    }

    public static SealEntity from(Seal seal) {
        SealEntity entity = new SealEntity();
        entity.serial = seal.serial().value();
        entity.type = seal.type();
        entity.status = seal.status();
        return entity;
    }

    public Seal toDomain() {
        return Seal.initLoaded(Serial.of(serial), type, status);
    }
}
