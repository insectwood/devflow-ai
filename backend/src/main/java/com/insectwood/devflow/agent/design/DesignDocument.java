package com.insectwood.devflow.agent.design;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** DES-DB-016. Regeneration adds a new document; earlier ones stay. */
@Entity
@Immutable
@Table(name = "design_documents")
class DesignDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "deliverable_id", nullable = false)
    private UUID deliverableId;

    @Column(name = "agent_run_id", nullable = false)
    private UUID agentRunId;

    /** Kept here because the run log holds no text written by users. */
    @Column(name = "additional_instructions", length = 1000)
    private String additionalInstructions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DesignDocument() {
    }

    DesignDocument(UUID deliverableId, UUID agentRunId, String additionalInstructions, Instant now) {
        this.deliverableId = deliverableId;
        this.agentRunId = agentRunId;
        this.additionalInstructions = additionalInstructions;
        this.createdAt = now.truncatedTo(ChronoUnit.MICROS);
    }

    UUID getId() {
        return id;
    }

    UUID getDeliverableId() {
        return deliverableId;
    }

    UUID getAgentRunId() {
        return agentRunId;
    }

    String getAdditionalInstructions() {
        return additionalInstructions;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
