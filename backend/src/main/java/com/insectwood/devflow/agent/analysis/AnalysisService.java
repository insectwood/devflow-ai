package com.insectwood.devflow.agent.analysis;

import static com.insectwood.devflow.common.InvalidFieldsException.field;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.insectwood.devflow.agent.AgentOrchestrator;
import com.insectwood.devflow.audit.AgentRunQueryService;
import com.insectwood.devflow.audit.AgentRunQueryService.SucceededRun;
import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableStatusPort;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.project.ProjectException.Reason;
import com.insectwood.devflow.project.ProjectService;
import com.insectwood.devflow.requirement.RequirementService;
import com.insectwood.devflow.requirement.RequirementStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** DES-API-020 to 023 (REQ-005, REQ-006). */
@Service
public class AnalysisService {

    public record Summary(UUID runId, String requestedByName, String model, int findingCount, int candidateCount,
            Instant finishedAt) {
    }

    public record FindingView(FindingKind kind, Severity severity, String description,
            List<String> requirementCodes) {
    }

    public record CandidateView(UUID id, UUID requirementId, String requirementCode, String text, boolean adopted) {
    }

    public record Detail(UUID runId, String model, Instant finishedAt, boolean latest, List<FindingView> findings,
            List<CandidateView> candidates, List<String> checkedPerspectives) {
    }

    public record Selection(UUID requirementId, List<UUID> candidateIds) {
    }

    private final AgentOrchestrator orchestrator;
    private final RequirementAnalysisAgent agent;
    private final AgentRunQueryService runs;
    private final ProjectAccess access;
    private final ProjectService projects;
    private final DeliverableStatusPort deliverables;
    private final RequirementService requirements;
    private final AnalysisFindingRepository findings;
    private final AcceptanceCandidateRepository candidates;
    private final ObjectMapper objectMapper;

    AnalysisService(AgentOrchestrator orchestrator, RequirementAnalysisAgent agent, AgentRunQueryService runs,
            ProjectAccess access, ProjectService projects, DeliverableStatusPort deliverables,
            RequirementService requirements, AnalysisFindingRepository findings,
            AcceptanceCandidateRepository candidates, ObjectMapper objectMapper) {
        this.orchestrator = orchestrator;
        this.agent = agent;
        this.runs = runs;
        this.access = access;
        this.projects = projects;
        this.deliverables = deliverables;
        this.requirements = requirements;
        this.findings = findings;
        this.candidates = candidates;
        this.objectMapper = objectMapper;
    }

    /** Runs an analysis and returns its run ID. Not transactional: the call must hold nothing. */
    public UUID run(UUID projectId, UUID userId) {
        return orchestrator.run(agent, projectId, userId).runId();
    }

    /** The project of an analysis URL, empty unless the ID names a successful analysis. */
    @Transactional(readOnly = true)
    public Optional<UUID> findProjectId(String runId) {
        try {
            return runs.findSucceededProjectId(UUID.fromString(runId), RequirementAnalysisAgent.PURPOSE);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Successful analyses only, newest first. */
    @Transactional(readOnly = true)
    public List<Summary> list(UUID projectId, UUID userId) {
        access.requireMember(projectId, userId);
        List<SucceededRun> found = runs.listSucceeded(projectId, RequirementAnalysisAgent.PURPOSE);
        List<UUID> ids = found.stream().map(SucceededRun::runId).toList();
        Map<UUID, Long> findingCounts = findings.findByAgentRunIdIn(ids).stream()
                .collect(Collectors.groupingBy(AnalysisFinding::getAgentRunId, Collectors.counting()));
        Map<UUID, Long> candidateCounts = candidates.findByAgentRunIdIn(ids).stream()
                .collect(Collectors.groupingBy(AcceptanceCandidate::getAgentRunId, Collectors.counting()));
        return found.stream()
                .map(run -> new Summary(run.runId(), run.requestedByName(), run.model(),
                        findingCounts.getOrDefault(run.runId(), 0L).intValue(),
                        candidateCounts.getOrDefault(run.runId(), 0L).intValue(), run.finishedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Detail get(UUID runId, UUID userId) {
        UUID projectId = projectOf(runId);
        access.requireMember(projectId, userId);
        return detail(projectId, runId);
    }

    /**
     * Replaces the acceptance criteria of the listed requirements with the selected candidates. The
     * checks run in the order of the detail design, and a refusal changes nothing.
     */
    @Transactional
    public Detail adopt(UUID runId, UUID userId, List<Selection> selections) {
        UUID projectId = projectOf(runId);
        access.lockForChange(projectId, userId);

        Map<UUID, RequirementService.Item> current = requirements.current(projectId).stream()
                .collect(Collectors.toMap(RequirementService.Item::id, Function.identity()));
        Map<UUID, List<String>> conditions = conditions(runId, selections, current);

        if (deliverables.findPhases(projectId).stream()
                .anyMatch(phase -> phase.type() == DeliverableType.REQUIREMENTS
                        && phase.status() != DeliverableStatus.DRAFT)) {
            throw new ProjectException(Reason.DELIVERABLE_LOCKED);
        }
        if (projects.hasActiveRun(projectId)) {
            throw new ProjectException(Reason.RUN_IN_PROGRESS);
        }
        if (!isLatest(projectId, runId)) {
            throw new AnalysisException(AnalysisException.Reason.ANALYSIS_NOT_LATEST);
        }
        // An edited requirement is DRAFT again, and these candidates were made from its old text
        if (conditions.keySet().stream().anyMatch(id -> current.get(id).status() != RequirementStatus.ANALYZED)) {
            throw new AnalysisException(AnalysisException.Reason.REQUIREMENT_NOT_ANALYZED);
        }
        requirements.replaceAcceptanceConditions(projectId, conditions);
        return detail(projectId, runId);
    }

    /** Validates the request (400) and turns it into the new criteria, in the order of the answer. */
    private Map<UUID, List<String>> conditions(UUID runId, List<Selection> selections,
            Map<UUID, RequirementService.Item> current) {
        if (selections == null || selections.isEmpty()) {
            throw invalidSelections();
        }
        List<AcceptanceCandidate> ofRun = candidates.findByAgentRunIdOrderBySeq(runId);
        Map<UUID, List<String>> conditions = new HashMap<>();
        for (Selection selection : selections) {
            if (selection == null || selection.candidateIds() == null
                    || !current.containsKey(selection.requirementId())
                    || conditions.containsKey(selection.requirementId())) {
                throw invalidSelections();
            }
            Set<UUID> chosen = new HashSet<>(selection.candidateIds());
            List<String> texts = new ArrayList<>(ofRun.stream()
                    .filter(c -> c.getRequirementId().equals(selection.requirementId()) && chosen.contains(c.getId()))
                    .map(AcceptanceCandidate::getText)
                    .toList());
            // Fewer texts than IDs: a duplicate, or an ID that is not this requirement's candidate
            if (texts.size() != selection.candidateIds().size()) {
                throw invalidSelections();
            }
            conditions.put(selection.requirementId(), texts);
        }
        return conditions;
    }

    private static InvalidFieldsException invalidSelections() {
        return new InvalidFieldsException(List.of(field("selections")));
    }

    private UUID projectOf(UUID runId) {
        return runs.findSucceededProjectId(runId, RequirementAnalysisAgent.PURPOSE)
                .orElseThrow(() -> new ProjectException(Reason.NOT_FOUND));
    }

    private boolean isLatest(UUID projectId, UUID runId) {
        return runs.listSucceeded(projectId, RequirementAnalysisAgent.PURPOSE).get(0).runId().equals(runId);
    }

    private Detail detail(UUID projectId, UUID runId) {
        List<SucceededRun> history = runs.listSucceeded(projectId, RequirementAnalysisAgent.PURPOSE);
        SucceededRun run = history.stream().filter(r -> r.runId().equals(runId)).findFirst().orElseThrow();
        Map<UUID, String> codes = requirements.codes(projectId);
        Map<UUID, List<String>> adopted = requirements.current(projectId).stream()
                .collect(Collectors.toMap(RequirementService.Item::id, RequirementService.Item::acceptanceConditions));
        List<FindingView> found = findings.findByAgentRunIdOrderBySeq(runId).stream()
                .map(f -> new FindingView(f.getKind(), f.getSeverity(), f.getDescription(), f.getRequirementCodes()))
                .toList();
        // Adopted means: the requirement has this text now. A deleted requirement has none.
        List<CandidateView> offered = candidates.findByAgentRunIdOrderBySeq(runId).stream()
                .map(c -> new CandidateView(c.getId(), c.getRequirementId(), codes.get(c.getRequirementId()),
                        c.getText(), adopted.getOrDefault(c.getRequirementId(), List.of()).contains(c.getText())))
                .toList();
        List<String> perspectives = objectMapper.readTree(run.outputJson()).get("checked_perspectives")
                .valueStream()
                .map(JsonNode::asString)
                .toList();
        return new Detail(runId, run.model(), run.finishedAt(), history.get(0).runId().equals(runId), found, offered,
                perspectives);
    }
}
