package com.insectwood.devflow.audit;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.insectwood.devflow.auth.UserDirectory;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.project.ProjectException.Reason;
import com.insectwood.devflow.project.ProjectRole;
import com.insectwood.devflow.project.ProjectService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** DES-API-034 and 035 (REQ-011). */
@Service
public class AgentRunQueryService {

    private static final String RUNNING = "RUNNING";
    private static final String INTERRUPTED = "INTERRUPTED";

    public record Summary(UUID id, AgentType agentType, String purpose, String requestedByName, String model,
            String status, String reasonCode, int attemptCount, Long totalInputTokens, Long totalOutputTokens,
            Instant startedAt, Instant finishedAt) {
    }

    public record AttemptView(int attemptNo, String failureClass, String validationMessage, Long inputTokens,
            Long outputTokens, Instant startedAt, Instant finishedAt) {
    }

    public record Detail(UUID id, AgentType agentType, String purpose, String requestedByName, String model,
            String status, String reasonCode, int attemptCount, Long totalInputTokens, Long totalOutputTokens,
            Instant startedAt, Instant finishedAt, String inputSummary, List<AttemptView> attempts, JsonNode output,
            boolean outputHidden) {
    }

    /** A run that saved its result, with the validated answer. */
    public record SucceededRun(UUID runId, String requestedByName, String model, Instant finishedAt,
            String outputJson) {
    }

    private final AgentRunRepository runs;
    private final AgentRunAttemptRepository attempts;
    private final AgentRunResultRepository results;
    private final ProjectAccess access;
    private final ProjectService projects;
    private final UserDirectory users;
    private final ObjectMapper objectMapper;

    AgentRunQueryService(AgentRunRepository runs, AgentRunAttemptRepository attempts,
            AgentRunResultRepository results, ProjectAccess access, ProjectService projects, UserDirectory users,
            ObjectMapper objectMapper) {
        this.runs = runs;
        this.attempts = attempts;
        this.results = results;
        this.access = access;
        this.projects = projects;
        this.users = users;
        this.objectMapper = objectMapper;
    }

    /** The project a run URL belongs to, for the access check. Empty for an unknown or malformed ID. */
    @Transactional(readOnly = true)
    public Optional<UUID> findProjectId(String runId) {
        try {
            return runs.findProjectId(UUID.fromString(runId));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Newest started first. The caller has checked the access to the project. */
    @Transactional(readOnly = true)
    public List<SucceededRun> listSucceeded(UUID projectId, String purpose) {
        List<AgentRun> found = runs.findSucceeded(projectId, purpose);
        Map<UUID, AgentRunResult> byRun = results.findByAgentRunIdIn(found.stream().map(AgentRun::getId).toList())
                .stream().collect(Collectors.toMap(AgentRunResult::getAgentRunId, Function.identity()));
        Map<UUID, String> names = users.displayNames(found.stream().map(AgentRun::getRequestedBy).toList());
        return found.stream().map(run -> {
            AgentRunResult result = byRun.get(run.getId());
            return new SucceededRun(run.getId(), names.get(run.getRequestedBy()), run.getModel(),
                    result.getFinishedAt(), result.getOutputJson());
        }).toList();
    }

    /** The project of a run of this purpose that succeeded, empty for any other run or ID. */
    @Transactional(readOnly = true)
    public Optional<UUID> findSucceededProjectId(UUID runId, String purpose) {
        return runs.findById(runId)
                .filter(run -> run.getPurpose().equals(purpose))
                .filter(run -> results.findByAgentRunIdIn(List.of(runId)).stream()
                        .anyMatch(result -> result.getStatus() == RunStatus.SUCCEEDED))
                .flatMap(run -> runs.findProjectId(runId));
    }

    /** Newest first. */
    @Transactional(readOnly = true)
    public List<Summary> list(UUID projectId, UUID userId) {
        access.requireMember(projectId, userId);
        return summaries(projectId, runs.findByProjectIdOrderByStartedAtDescIdDesc(projectId)).summaries();
    }

    /** A member who is only a VIEWER does not get the output or the validation messages. */
    @Transactional(readOnly = true)
    public Detail get(UUID runId, UUID userId) {
        UUID projectId = runs.findProjectId(runId).orElseThrow(() -> new ProjectException(Reason.NOT_FOUND));
        boolean hidden = access.requireMember(projectId, userId).equals(Set.of(ProjectRole.VIEWER));
        AgentRun run = runs.findById(runId).orElseThrow();
        Loaded loaded = summaries(projectId, List.of(run));
        Summary s = loaded.summaries().get(0);
        List<AttemptView> views = loaded.attempts().getOrDefault(runId, List.of()).stream()
                .map(a -> new AttemptView(a.getAttemptNo(), a.getFailureClass(),
                        hidden ? null : a.getValidationMessage(), a.getInputTokens(), a.getOutputTokens(),
                        a.getStartedAt(), a.getFinishedAt()))
                .toList();
        AgentRunResult result = loaded.results().get(runId);
        JsonNode output = hidden || result == null || result.getOutputJson() == null ? null
                : objectMapper.readTree(result.getOutputJson());
        return new Detail(s.id(), s.agentType(), s.purpose(), s.requestedByName(), s.model(), s.status(),
                s.reasonCode(), s.attemptCount(), s.totalInputTokens(), s.totalOutputTokens(), s.startedAt(),
                s.finishedAt(), run.getInputSummary(), views, output, hidden);
    }

    private record Loaded(List<Summary> summaries, Map<UUID, List<AgentRunAttempt>> attempts,
            Map<UUID, AgentRunResult> results) {
    }

    /**
     * The runs are read first, then the active-run mark, then the results. A run that ends in between
     * clears the mark and writes its result together, so it is never taken for an interrupted one.
     */
    private Loaded summaries(UUID projectId, List<AgentRun> found) {
        Optional<UUID> running = projects.runningRunId(projectId);
        List<UUID> ids = found.stream().map(AgentRun::getId).toList();
        Map<UUID, AgentRunResult> byRun = results.findByAgentRunIdIn(ids).stream()
                .collect(Collectors.toMap(AgentRunResult::getAgentRunId, Function.identity()));
        Map<UUID, List<AgentRunAttempt>> made = attempts.findByAgentRunIdInOrderByAttemptNo(ids).stream()
                .collect(Collectors.groupingBy(AgentRunAttempt::getAgentRunId));
        Map<UUID, String> names = users.displayNames(found.stream().map(AgentRun::getRequestedBy).toList());
        List<Summary> summaries = found.stream().map(run -> {
            AgentRunResult result = byRun.get(run.getId());
            String status = result != null ? result.getStatus().name()
                    : running.filter(run.getId()::equals).isPresent() ? RUNNING : INTERRUPTED;
            return new Summary(run.getId(), run.getAgentType(), run.getPurpose(), names.get(run.getRequestedBy()),
                    run.getModel(), status, result == null ? null : result.getReasonCode(),
                    made.getOrDefault(run.getId(), List.of()).size(),
                    result == null ? null : result.getTotalInputTokens(),
                    result == null ? null : result.getTotalOutputTokens(), run.getStartedAt(),
                    result == null ? null : result.getFinishedAt());
        }).toList();
        return new Loaded(summaries, made, byRun);
    }
}
