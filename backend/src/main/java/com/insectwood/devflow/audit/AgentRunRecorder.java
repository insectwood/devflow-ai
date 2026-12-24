package com.insectwood.devflow.audit;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes the run log and counts calls (REQ-011, NFR-003). Each method joins the caller's transaction or
 * commits on its own, so that an attempt recorded outside a transaction stays whatever happens next.
 */
@Service
public class AgentRunRecorder {

    /** A "day" of the daily call cap (DES-FLW-001). */
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Tokyo");

    public record NewRun(UUID projectId, AgentType agentType, String purpose, UUID requestedBy, String model,
            String inputSummary, Instant startedAt) {
    }

    /** The message holds locations and broken rules only, never the answer itself. */
    public record Attempt(int attemptNo, String failureClass, String validationMessage, Long inputTokens,
            Long outputTokens, Instant startedAt, Instant finishedAt) {
    }

    private final AgentRunRepository runs;
    private final AgentRunAttemptRepository attempts;
    private final AgentRunResultRepository results;

    AgentRunRecorder(AgentRunRepository runs, AgentRunAttemptRepository attempts, AgentRunResultRepository results) {
        this.runs = runs;
        this.attempts = attempts;
        this.results = results;
    }

    @Transactional
    public UUID start(NewRun run) {
        return runs.save(new AgentRun(run.projectId(), run.agentType(), run.purpose(), run.requestedBy(),
                run.model(), run.inputSummary(), micros(run.startedAt()))).getId();
    }

    @Transactional
    public void attempt(UUID runId, Attempt attempt) {
        attempts.save(new AgentRunAttempt(runId, new Attempt(attempt.attemptNo(), attempt.failureClass(),
                attempt.validationMessage(), attempt.inputTokens(), attempt.outputTokens(),
                micros(attempt.startedAt()), micros(attempt.finishedAt()))));
    }

    /** The token totals come from the recorded attempts, for every status. */
    @Transactional
    public void result(UUID runId, RunStatus status, String reasonCode, String outputJson, Instant finishedAt) {
        List<AgentRunAttempt> made = attempts.findByAgentRunIdInOrderByAttemptNo(List.of(runId));
        results.save(new AgentRunResult(runId, status, reasonCode, outputJson,
                total(made, AgentRunAttempt::getInputTokens), total(made, AgentRunAttempt::getOutputTokens),
                micros(finishedAt)));
    }

    /** Calls made for the project on the Tokyo day of {@code now}; a retry counts as one call. */
    @Transactional(readOnly = true)
    public long countCallsOfDay(UUID projectId, Instant now) {
        LocalDate day = LocalDate.ofInstant(now, DAY_ZONE);
        return attempts.countByProject(projectId, day.atStartOfDay(DAY_ZONE).toInstant(),
                day.plusDays(1).atStartOfDay(DAY_ZONE).toInstant());
    }

    /** The sum of the known values, null when none is known. */
    private static Long total(List<AgentRunAttempt> made, Function<AgentRunAttempt, Long> tokens) {
        return made.stream().map(tokens).filter(Objects::nonNull).reduce(Long::sum).orElse(null);
    }

    // The database keeps microseconds
    private static Instant micros(Instant instant) {
        return instant.truncatedTo(ChronoUnit.MICROS);
    }
}
