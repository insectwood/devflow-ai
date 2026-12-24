package com.insectwood.devflow.audit;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** DES-DB-013, append-only. */
@Entity
@Immutable
@Table(name = "agent_runs")
class AgentRun {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "agent_type", nullable = false)
    private AgentType agentType;

    @Column(nullable = false, length = 50)
    private String purpose;

    @Column(name = "requested_by", nullable = false)
    private UUID requestedBy;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(name = "input_summary", nullable = false, length = 500)
    private String inputSummary;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    protected AgentRun() {
    }

    AgentRun(UUID projectId, AgentType agentType, String purpose, UUID requestedBy, String model,
            String inputSummary, Instant startedAt) {
        this.projectId = projectId;
        this.agentType = agentType;
        this.purpose = purpose;
        this.requestedBy = requestedBy;
        this.model = model;
        this.inputSummary = inputSummary;
        this.startedAt = startedAt;
    }

    UUID getId() {
        return id;
    }

    AgentType getAgentType() {
        return agentType;
    }

    String getPurpose() {
        return purpose;
    }

    UUID getRequestedBy() {
        return requestedBy;
    }

    String getModel() {
        return model;
    }

    String getInputSummary() {
        return inputSummary;
    }

    Instant getStartedAt() {
        return startedAt;
    }
}
