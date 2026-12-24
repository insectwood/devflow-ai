package com.insectwood.devflow.audit;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** DES-DB-014, append-only. */
@Entity
@Immutable
@Table(name = "agent_run_attempts")
class AgentRunAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "agent_run_id", nullable = false)
    private UUID agentRunId;

    @Column(name = "attempt_no", nullable = false)
    private int attemptNo;

    /** Null when the attempt succeeded. */
    @Column(name = "failure_class", length = 30)
    private String failureClass;

    @Column(name = "validation_message", length = 1000)
    private String validationMessage;

    @Column(name = "input_tokens")
    private Long inputTokens;

    @Column(name = "output_tokens")
    private Long outputTokens;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at", nullable = false)
    private Instant finishedAt;

    protected AgentRunAttempt() {
    }

    AgentRunAttempt(UUID agentRunId, AgentRunRecorder.Attempt attempt) {
        this.agentRunId = agentRunId;
        this.attemptNo = attempt.attemptNo();
        this.failureClass = attempt.failureClass();
        this.validationMessage = attempt.validationMessage();
        this.inputTokens = attempt.inputTokens();
        this.outputTokens = attempt.outputTokens();
        this.startedAt = attempt.startedAt();
        this.finishedAt = attempt.finishedAt();
    }

    UUID getAgentRunId() {
        return agentRunId;
    }

    int getAttemptNo() {
        return attemptNo;
    }

    String getFailureClass() {
        return failureClass;
    }

    String getValidationMessage() {
        return validationMessage;
    }

    Long getInputTokens() {
        return inputTokens;
    }

    Long getOutputTokens() {
        return outputTokens;
    }

    Instant getStartedAt() {
        return startedAt;
    }

    Instant getFinishedAt() {
        return finishedAt;
    }
}
