package com.insectwood.devflow.agent.design;

import java.io.Serializable;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** DES-DB-018: the source of the traceability table. */
@Entity
@Immutable
@Table(name = "design_item_requirements")
class DesignItemRequirement {

    @Embeddable
    record Key(
            @Column(name = "design_item_id") UUID designItemId,
            @Column(name = "requirement_id") UUID requirementId) implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DesignItemRequirement() {
    }

    DesignItemRequirement(UUID designItemId, UUID requirementId, Instant now) {
        this.id = new Key(designItemId, requirementId);
        this.createdAt = now.truncatedTo(ChronoUnit.MICROS);
    }

    Key getId() {
        return id;
    }
}
