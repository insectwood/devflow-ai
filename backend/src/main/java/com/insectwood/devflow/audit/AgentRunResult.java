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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** DES-DB-015, append-only. */
@Entity
@Immutable
@Table(name = "agent_run_results")
class AgentRunResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "agent_run_id", nullable = false, unique = true)
    private UUID agentRunId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RunStatus status;

    @Column(name = "reason_code", length = 30)
    private String reasonCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "output_json")
    private String outputJson;

    @Column(name = "total_input_tokens")
    private Long totalInputTokens;

    @Column(name = "total_output_tokens")
    private Long totalOutputTokens;

    @Column(name = "finished_at", nullable = false)
    private Instant finishedAt;

    protected AgentRunResult() {
    }

    AgentRunResult(UUID agentRunId, RunStatus status, String reasonCode, String outputJson, Long totalInputTokens,
            Long totalOutputTokens, Instant finishedAt) {
        this.agentRunId = agentRunId;
        this.status = status;
        this.reasonCode = reasonCode;
        this.outputJson = outputJson;
        this.totalInputTokens = totalInputTokens;
        this.totalOutputTokens = totalOutputTokens;
        this.finishedAt = finishedAt;
    }

    UUID getAgentRunId() {
        return agentRunId;
    }

    RunStatus getStatus() {
        return status;
    }

    String getReasonCode() {
        return reasonCode;
    }

    String getOutputJson() {
        return outputJson;
    }

    Long getTotalInputTokens() {
        return totalInputTokens;
    }

    Long getTotalOutputTokens() {
        return totalOutputTokens;
    }

    Instant getFinishedAt() {
        return finishedAt;
    }
}
