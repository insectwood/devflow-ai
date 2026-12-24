package com.insectwood.devflow.agent.analysis;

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

/** DES-DB-009, read-only once saved. */
@Entity
@Immutable
@Table(name = "acceptance_candidates")
class AcceptanceCandidate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "agent_run_id", nullable = false)
    private UUID agentRunId;

    @Column(nullable = false)
    private int seq;

    @Column(name = "requirement_id", nullable = false)
    private UUID requirementId;

    @Column(nullable = false, length = 300)
    private String text;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AcceptanceCandidate() {
    }

    AcceptanceCandidate(UUID agentRunId, int seq, UUID requirementId, String text) {
        this.agentRunId = agentRunId;
        this.seq = seq;
        this.requirementId = requirementId;
        this.text = text;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    UUID getId() {
        return id;
    }

    UUID getAgentRunId() {
        return agentRunId;
    }

    UUID getRequirementId() {
        return requirementId;
    }

    String getText() {
        return text;
    }
}
