package com.insectwood.devflow.agent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.insectwood.devflow.agent.AgentException.Code;
import com.insectwood.devflow.audit.AgentRunRecorder;
import com.insectwood.devflow.audit.AgentRunRecorder.Attempt;
import com.insectwood.devflow.audit.AgentRunRecorder.NewRun;
import com.insectwood.devflow.audit.RunStatus;
import com.insectwood.devflow.llm.LlmClient;
import com.insectwood.devflow.llm.LlmException;
import com.insectwood.devflow.llm.LlmException.FailureClass;
import com.insectwood.devflow.llm.LlmProperties;
import com.insectwood.devflow.llm.LlmRequest;
import com.insectwood.devflow.llm.LlmResponse;
import com.insectwood.devflow.project.ActiveRun;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.project.ProjectService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The common AI call pipeline (DES-FLW-001): a short start transaction, at most three calls outside any
 * transaction, and a short finish transaction.
 */
@Service
public class AgentOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestrator.class);

    private static final int MAX_ATTEMPTS = 3;
    /** The mark outlives the whole-run limit by this much. */
    private static final Duration EXPIRY_MARGIN = Duration.ofSeconds(60);
    private static final Duration MAX_RETRY_AFTER = Duration.ofSeconds(30);
    private static final Duration FIRST_WAIT = Duration.ofSeconds(2);
    private static final Duration SECOND_WAIT = Duration.ofSeconds(4);
    /** No retry when less than this would be left after the wait. */
    private static final Duration MIN_TIME_FOR_RETRY = Duration.ofSeconds(30);
    private static final int MAX_RETRY_ERRORS = 10;
    private static final int INPUT_SUMMARY_MAX = 500;
    private static final int VALIDATION_MESSAGE_MAX = 1000;

    private static final String INPUT_TOO_LARGE = "INPUT_TOO_LARGE";
    private static final String LIMIT_EXCEEDED = "LIMIT_EXCEEDED";
    private static final String TIME_LIMIT = "TIME_LIMIT";
    private static final String INTERNAL_ERROR = "INTERNAL_ERROR";
    private static final String GATE_NOT_PASSED = "GATE_NOT_PASSED";
    private static final String SCHEMA_INVALID = "SCHEMA_INVALID";
    private static final String REFERENCE_INVALID = "REFERENCE_INVALID";

    public record Run<O>(UUID runId, O output) {
    }

    private final LlmClient llm;
    private final LlmProperties properties;
    private final ProjectAccess access;
    private final ProjectService projects;
    private final AgentRunRecorder recorder;
    private final OutputValidator validator;
    private final Sleeper sleeper;
    private final Clock clock;
    private final TransactionTemplate transaction;

    AgentOrchestrator(LlmClient llm, LlmProperties properties, ProjectAccess access, ProjectService projects,
            AgentRunRecorder recorder, OutputValidator validator, Sleeper sleeper, Clock clock,
            PlatformTransactionManager transactionManager) {
        this.llm = llm;
        this.properties = properties;
        this.access = access;
        this.projects = projects;
        this.recorder = recorder;
        this.validator = validator;
        this.sleeper = sleeper;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Runs the agent for a PM of the project and returns the saved result.
     *
     * @throws AgentException when the run was refused or did not succeed
     * @throws ProjectException when the user may not start it or a run is already active
     * @throws IllegalStateException when called inside a transaction, which would hold the project lock
     *         and a connection during the call
     */
    public <I, O> Run<O> run(Agent<I, O> agent, UUID projectId, UUID userId) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("An agent run must not be started inside a transaction");
        }
        if (!llm.isConfigured()) {
            throw new AgentException(Code.LLM_NOT_CONFIGURED, null);
        }
        Started<I> started = transaction.execute(status -> start(agent, projectId, userId));
        // Thrown only now, after the commit, so that the rejected run stays recorded
        if (started.violation() != null) {
            throw new AgentException(Code.GATE_NOT_PASSED, Map.of(
                    "reason", started.violation().reason(),
                    "remaining_steps", started.violation().remainingSteps()));
        }

        Outcome<O> outcome;
        try {
            outcome = call(agent, projectId, started);
            if (!finish(agent, projectId, started, outcome)) {
                throw new AgentException(Code.RUN_DISCARDED, Map.of("run_id", started.runId()));
            }
        } catch (AgentException e) {
            throw e;
        } catch (RuntimeException | Error e) {
            abandon(agent, projectId, started, e);
            throw e;
        }
        if (outcome.failure() != null) {
            throw outcome.failure();
        }
        return new Run<>(started.runId(), outcome.value());
    }

    private record Started<I>(UUID runId, I input, Instant deadline, GateViolation violation) {
    }

    private <I, O> Started<I> start(Agent<I, O> agent, UUID projectId, UUID userId) {
        access.lockForChange(projectId, userId);
        if (projects.hasActiveRun(projectId)) {
            throw new ProjectException(ProjectException.Reason.RUN_IN_PROGRESS);
        }
        I input = agent.readInput(projectId);
        Instant now = clock.instant();
        UUID runId = recorder.start(new NewRun(projectId, agent.type(), agent.purpose(), userId, llm.model(),
                truncate(agent.inputSummary(input), INPUT_SUMMARY_MAX), now));
        GateViolation violation = agent.checkGate(projectId).orElse(null);
        if (violation != null) {
            recorder.result(runId, RunStatus.REJECTED_GATE, GATE_NOT_PASSED, null, clock.instant());
        } else {
            projects.markRun(projectId, runId, now.plus(properties.runTimeout()).plus(EXPIRY_MARGIN));
        }
        return new Started<>(runId, input, now.plus(properties.runTimeout()), violation);
    }

    /** How the calls ended: a value to save, or the result to record and the error to answer with. */
    private record Outcome<O>(O value, String json, RunStatus status, String reasonCode, AgentException failure) {
    }

    private <I, O> Outcome<O> call(Agent<I, O> agent, UUID projectId, Started<I> run) {
        List<String> errors = List.of();
        boolean truncated = false;
        for (int attemptNo = 1;; attemptNo++) {
            Prompt prompt = prompt(agent, run.input(), errors, truncated);
            // Limits are checked against the complete prompt, immediately before every attempt
            if (length(prompt.system()) + length(prompt.user()) > properties.inputLimitChars()) {
                return limited(run, attemptNo, INPUT_TOO_LARGE, Code.INPUT_TOO_LARGE, properties.inputLimitChars());
            }
            if (recorder.countCallsOfDay(projectId, clock.instant()) >= properties.dailyCallLimit()) {
                return limited(run, attemptNo, LIMIT_EXCEEDED, Code.LIMIT_EXCEEDED, properties.dailyCallLimit());
            }
            Instant startedAt = clock.instant();
            Duration remaining = Duration.between(startedAt, run.deadline());
            if (!remaining.isPositive()) {
                return failed(run, TIME_LIMIT);
            }
            Duration timeout = remaining.compareTo(properties.callTimeout()) < 0 ? remaining : properties.callTimeout();

            String failure;
            boolean retryable = true;
            Duration retryAfter = null;
            try {
                LlmResponse response = llm.complete(new LlmRequest(agent.type().name(), prompt.system(),
                        prompt.user(), properties.maxTokens(), timeout));
                OutputValidator.Result<O> result =
                        validator.validate(response.text(), agent.schema(), agent.outputType());
                failure = result.errors().isEmpty() ? null : SCHEMA_INVALID;
                List<String> found = result.errors();
                if (failure == null) {
                    found = agent.validateReferences(run.input(), result.value());
                    failure = found.isEmpty() ? null : REFERENCE_INVALID;
                }
                recorder.attempt(run.runId(), new Attempt(attemptNo, failure,
                        failure == null ? null : truncate(String.join("; ", found), VALIDATION_MESSAGE_MAX),
                        response.inputTokens(), response.outputTokens(), startedAt, clock.instant()));
                if (failure == null) {
                    return new Outcome<>(result.value(), result.json(), RunStatus.SUCCEEDED, null, null);
                }
                errors = found;
            } catch (LlmException e) {
                failure = e.getFailureClass().name();
                retryable = e.getFailureClass().retryable();
                retryAfter = e.getRetryAfter().orElse(null);
                truncated |= e.getFailureClass() == FailureClass.TRUNCATED;
                recorder.attempt(run.runId(), new Attempt(attemptNo, failure, null, e.getInputTokens(),
                        e.getOutputTokens(), startedAt, clock.instant()));
            }

            if (!retryable || attemptNo == MAX_ATTEMPTS) {
                return failed(run, failure);
            }
            Duration wait = retryAfter == null ? (attemptNo == 1 ? FIRST_WAIT : SECOND_WAIT)
                    : retryAfter.compareTo(MAX_RETRY_AFTER) > 0 ? MAX_RETRY_AFTER : retryAfter;
            if (Duration.between(clock.instant(), run.deadline()).minus(wait).compareTo(MIN_TIME_FOR_RETRY) < 0) {
                return failed(run, TIME_LIMIT);
            }
            sleeper.sleep(wait);
        }
    }

    /** The first prompt plus what was wrong. The earlier answer itself is not sent back. */
    private <I, O> Prompt prompt(Agent<I, O> agent, I input, List<String> errors, boolean truncated) {
        Prompt first = agent.prompt(input);
        StringBuilder user = new StringBuilder(first.user());
        if (truncated) {
            user.append("\n\nThe previous answer was cut off at the length limit. Answer more concisely.");
        }
        if (!errors.isEmpty()) {
            user.append("\n\nThe previous answer was rejected. Correct these errors and answer again:");
            errors.stream().limit(MAX_RETRY_ERRORS).forEach(error -> user.append("\n- ").append(error));
        }
        return new Prompt(first.system() + "\n\n" + PromptData.RULE, user.toString());
    }

    private static <O> Outcome<O> failed(Started<?> run, String reasonCode) {
        return new Outcome<>(null, null, RunStatus.FAILED, reasonCode,
                new AgentException(Code.AGENT_FAILED, Map.of("run_id", run.runId())));
    }

    /** Before the first attempt the limit is the answer; before a retry the run has failed. */
    private static <O> Outcome<O> limited(Started<?> run, int attemptNo, String reasonCode, Code code, int limit) {
        if (attemptNo > 1) {
            return failed(run, reasonCode);
        }
        return new Outcome<>(null, null, RunStatus.REJECTED_LIMIT, reasonCode,
                new AgentException(code, Map.of("limit", limit)));
    }

    /**
     * The finish transaction. A run whose mark has expired is discarded even when nothing replaced it,
     * because changes to the project are allowed again from then on.
     *
     * @return false when the run was discarded
     */
    private <I, O> boolean finish(Agent<I, O> agent, UUID projectId, Started<I> run, Outcome<O> outcome) {
        return transaction.execute(status -> {
            access.lock(projectId);
            // Read after the lock, with the clock that set the expiry
            ActiveRun mark = projects.activeRun(projectId)
                    .filter(active -> active.runId().equals(run.runId()))
                    .orElse(null);
            boolean valid = mark != null && mark.expiresAt().isAfter(clock.instant());
            if (!valid) {
                recorder.result(run.runId(), RunStatus.DISCARDED, null, null, clock.instant());
            } else {
                if (outcome.status() == RunStatus.SUCCEEDED) {
                    agent.save(projectId, run.runId(), run.input(), outcome.value());
                }
                recorder.result(run.runId(), outcome.status(), outcome.reasonCode(), outcome.json(), clock.instant());
            }
            projects.clearRun(projectId, run.runId());
            return valid;
        });
    }

    /**
     * After an unexpected error, records the failure in a new transaction and releases the project,
     * which would otherwise stay blocked until the mark expires.
     */
    private <I, O> void abandon(Agent<I, O> agent, UUID projectId, Started<I> run, Throwable cause) {
        try {
            finish(agent, projectId, run, new Outcome<O>(null, null, RunStatus.FAILED, INTERNAL_ERROR, null));
        } catch (RuntimeException e) {
            log.error("Could not record the failure of agent run {}", run.runId(), e);
            cause.addSuppressed(e);
        }
    }

    private static int length(String text) {
        return text.codePointCount(0, text.length());
    }

    private static String truncate(String text, int max) {
        return length(text) <= max ? text : text.substring(0, text.offsetByCodePoints(0, max));
    }
}
