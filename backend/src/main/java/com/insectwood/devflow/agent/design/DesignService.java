package com.insectwood.devflow.agent.design;

import static com.insectwood.devflow.common.InvalidFieldsException.field;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import com.insectwood.devflow.agent.AgentOrchestrator;
import com.insectwood.devflow.audit.AgentRunQueryService;
import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.common.TextRules;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.requirement.RequirementCategory;
import com.insectwood.devflow.workflow.ApprovalQueryService;
import com.insectwood.devflow.workflow.DesignWorkflowService;
import com.insectwood.devflow.workflow.DesignWorkflowService.ApprovedRequirement;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** DES-API-030, 032 and 033 (REQ-008, REQ-013). */
@Service
public class DesignService {

    private static final int INSTRUCTIONS_MAX = 1000;

    public record ItemView(String code, ItemType type, String title, String body, List<String> requirementCodes) {
    }

    public record Detail(UUID id, UUID projectId, UUID runId, String model, Instant createdAt, boolean current,
            String additionalInstructions, List<ItemView> items) {
    }

    public record ItemRef(String code, ItemType type, String title) {
    }

    public record TraceRow(String requirementCode, String title, RequirementCategory category, boolean mapped,
            List<ItemRef> items) {
    }

    private final AgentOrchestrator orchestrator;
    private final BasicDesignAgentFactory agents;
    private final DesignDocumentRepository documents;
    private final DesignItems items;
    private final DesignWorkflowService workflow;
    private final ApprovalQueryService deliverables;
    private final AgentRunQueryService runs;
    private final ProjectAccess access;

    DesignService(AgentOrchestrator orchestrator, BasicDesignAgentFactory agents,
            DesignDocumentRepository documents, DesignItems items, DesignWorkflowService workflow,
            ApprovalQueryService deliverables, AgentRunQueryService runs, ProjectAccess access) {
        this.orchestrator = orchestrator;
        this.agents = agents;
        this.documents = documents;
        this.items = items;
        this.workflow = workflow;
        this.deliverables = deliverables;
        this.runs = runs;
        this.access = access;
    }

    /**
     * Generates a design and returns the ID of the new document. Not transactional: the call must hold
     * nothing.
     */
    public UUID generate(UUID projectId, UUID userId, String additionalInstructions) {
        BasicDesignAgent agent = agents.create(clean(additionalInstructions));
        UUID runId = orchestrator.run(agent, projectId, userId).runId();
        return documents.findByAgentRunId(runId).orElseThrow().getId();
    }

    /** The project of a design URL, empty for an unknown or malformed ID. */
    @Transactional(readOnly = true)
    public Optional<UUID> findProjectId(String designId) {
        try {
            return documents.findById(UUID.fromString(designId))
                    .flatMap(document -> deliverables.findProjectId(document.getDeliverableId().toString()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Transactional(readOnly = true)
    public Detail get(UUID designId, UUID userId) {
        DesignDocument document = read(designId);
        UUID projectId = projectOf(document);
        access.requireMember(projectId, userId);
        Map<UUID, String> codes = approved(projectId).stream()
                .collect(Collectors.toMap(ApprovedRequirement::requirementId, ApprovedRequirement::code));
        List<ItemView> views = items.of(designId).stream()
                .map(item -> new ItemView(item.code(), item.type(), item.title(), item.body(),
                        item.requirementIds().stream().map(codes::get).sorted().toList()))
                .toList();
        String model = runs.listSucceeded(projectId, BasicDesignAgent.PURPOSE).stream()
                .filter(run -> run.runId().equals(document.getAgentRunId()))
                .findFirst()
                .orElseThrow()
                .model();
        boolean current = workflow.currentDesignDocumentId(projectId).filter(designId::equals).isPresent();
        return new Detail(designId, projectId, document.getAgentRunId(), model, document.getCreatedAt(), current,
                document.getAdditionalInstructions(), views);
    }

    /** Every approved requirement in number order, with the items of this design that cover it. */
    @Transactional(readOnly = true)
    public List<TraceRow> traceability(UUID designId, UUID userId) {
        UUID projectId = projectOf(read(designId));
        access.requireMember(projectId, userId);
        List<DesignItems.Item> found = items.of(designId);
        return approved(projectId).stream().map(requirement -> {
            List<ItemRef> covering = found.stream()
                    .filter(item -> item.requirementIds().contains(requirement.requirementId()))
                    .map(item -> new ItemRef(item.code(), item.type(), item.title()))
                    .toList();
            return new TraceRow(requirement.code(), requirement.title(), requirement.category(), !covering.isEmpty(),
                    covering);
        }).toList();
    }

    /** A design exists only after the requirements are approved, which is final. */
    private List<ApprovedRequirement> approved(UUID projectId) {
        return workflow.approvedRequirements(projectId);
    }

    private DesignDocument read(UUID designId) {
        return documents.findById(designId)
                .orElseThrow(() -> new ProjectException(ProjectException.Reason.NOT_FOUND));
    }

    private UUID projectOf(DesignDocument document) {
        return deliverables.findProjectId(document.getDeliverableId().toString()).orElseThrow();
    }

    /** Trimmed; blank means none. */
    private static String clean(String instructions) {
        String text = instructions == null ? "" : instructions.strip();
        List<InvalidFieldsException.Violation> invalid = new ArrayList<>();
        if (TextRules.length(text) > INSTRUCTIONS_MAX || TextRules.hasNul(text)) {
            invalid.add(field("additional_instructions"));
            throw new InvalidFieldsException(invalid);
        }
        return text.isEmpty() ? null : text;
    }
}
