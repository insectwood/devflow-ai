package com.insectwood.devflow.agent.analysis;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** DES-DB-008, read-only once saved. */
@Entity
@Immutable
@Table(name = "analysis_findings")
class AnalysisFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "agent_run_id", nullable = false)
    private UUID agentRunId;

    @Column(nullable = false)
    private int seq;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FindingKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Severity severity;

    @Column(nullable = false, length = 500)
    private String description;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "requirement_codes", nullable = false, columnDefinition = "text[]")
    private List<String> requirementCodes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AnalysisFinding() {
    }

    AnalysisFinding(UUID agentRunId, int seq, FindingKind kind, Severity severity, String description,
            List<String> requirementCodes) {
        this.agentRunId = agentRunId;
        this.seq = seq;
        this.kind = kind;
        this.severity = severity;
        this.description = description;
        this.requirementCodes = List.copyOf(requirementCodes);
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    UUID getAgentRunId() {
        return agentRunId;
    }

    FindingKind getKind() {
        return kind;
    }

    Severity getSeverity() {
        return severity;
    }

    String getDescription() {
        return description;
    }

    List<String> getRequirementCodes() {
        return List.copyOf(requirementCodes);
    }
}
