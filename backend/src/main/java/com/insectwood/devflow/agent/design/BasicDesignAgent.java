package com.insectwood.devflow.agent.design;

import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.insectwood.devflow.agent.Agent;
import com.insectwood.devflow.agent.GateViolation;
import com.insectwood.devflow.agent.Prompt;
import com.insectwood.devflow.agent.PromptData;
import com.insectwood.devflow.audit.AgentType;
import com.insectwood.devflow.common.TextRules;
import com.insectwood.devflow.requirement.RequirementCategory;
import com.insectwood.devflow.workflow.ApprovalQueryService;
import com.insectwood.devflow.workflow.DesignWorkflowService;
import com.insectwood.devflow.workflow.DesignWorkflowService.ApprovedRequirement;

/**
 * The basic design agent (REQ-008, DES-FLW-005). The additional instructions differ for every run, so an
 * instance serves one run; it is made by {@link BasicDesignAgentFactory}.
 */
class BasicDesignAgent implements Agent<BasicDesignAgent.Input, BasicDesignAgent.Output> {

    static final String PURPOSE = "BASIC_DESIGN_GENERATION";

    /** An item of the current design. Its code only lets the model understand references to it. */
    record PreviousItem(String code, ItemType type, String title, String body, List<String> requirementCodes) {
    }

    /**
     * {@code requirements} is empty while they are not approved; the gate then refuses the run. The other
     * values are empty or null on a first generation.
     */
    record Input(List<ApprovedRequirement> requirements, List<PreviousItem> previousItems,
            List<String> unmappedCodes, String rejectionComment, String additionalInstructions) {
    }

    record Item(ItemType type, String title, String body, List<String> requirementCodes) {
    }

    record Output(List<Item> items) {
    }

    /** What the model sees of a requirement. */
    private record Data(String code, String title, RequirementCategory category, String originalText,
            List<String> acceptanceConditions) {
    }

    private final BasicDesignAgentFactory shared;
    private final DesignWorkflowService workflow;
    private final ApprovalQueryService gates;
    private final PromptData promptData;
    private final Clock clock;
    private final String additionalInstructions;

    BasicDesignAgent(BasicDesignAgentFactory shared, DesignWorkflowService workflow, ApprovalQueryService gates,
            PromptData promptData, Clock clock, String additionalInstructions) {
        this.shared = shared;
        this.workflow = workflow;
        this.gates = gates;
        this.promptData = promptData;
        this.clock = clock;
        this.additionalInstructions = additionalInstructions;
    }

    @Override
    public AgentType type() {
        return AgentType.DESIGN;
    }

    @Override
    public String purpose() {
        return PURPOSE;
    }

    /**
     * Does not fail when the requirements are not approved: the run must be recorded before the gate
     * refuses it (REQ-009).
     */
    @Override
    public Input readInput(UUID projectId) {
        workflow.requireChangeable(projectId);
        List<ApprovedRequirement> requirements = workflow.approvedRequirements(projectId);
        UUID current = workflow.currentDesignDocumentId(projectId).orElse(null);
        if (requirements.isEmpty() || current == null) {
            return new Input(requirements, List.of(), List.of(), null, additionalInstructions);
        }
        Map<UUID, String> codes = new HashMap<>();
        requirements.forEach(r -> codes.put(r.requirementId(), r.code()));
        List<DesignItems.Item> items = shared.items().of(current);
        Set<UUID> mapped = new HashSet<>();
        items.forEach(item -> mapped.addAll(item.requirementIds()));
        List<PreviousItem> previous = items.stream()
                .map(item -> new PreviousItem(item.code(), item.type(), item.title(), item.body(),
                        item.requirementIds().stream().map(codes::get).sorted().toList()))
                .toList();
        List<String> unmapped = requirements.stream()
                .filter(r -> !mapped.contains(r.requirementId()))
                .map(ApprovedRequirement::code)
                .toList();
        return new Input(requirements, previous, unmapped,
                workflow.previousRejectionComment(projectId).orElse(null), additionalInstructions);
    }

    @Override
    public String inputSummary(Input input) {
        int characters = input.requirements().stream()
                .mapToInt(r -> TextRules.length(r.title()) + TextRules.length(r.originalText())
                        + r.acceptanceConditions().stream().mapToInt(TextRules::length).sum())
                .sum();
        return "プロンプト%s、要件%d件、%s文字、%s".formatted(shared.promptVersion(), input.requirements().size(),
                NumberFormat.getIntegerInstance(Locale.JAPAN).format(characters),
                input.previousItems().isEmpty() ? "新規" : "再生成（前回%d項目）".formatted(input.previousItems().size()));
    }

    @Override
    public Optional<GateViolation> checkGate(UUID projectId) {
        ApprovalQueryService.Gate gate = gates.requirementsGate(projectId);
        return gate.passed() ? Optional.empty()
                : Optional.of(new GateViolation(gate.reason().name(), gate.remainingSteps()));
    }

    @Override
    public Prompt prompt(Input input) {
        List<String> blocks = new ArrayList<>();
        blocks.add(promptData.block("requirements", input.requirements().stream()
                .map(r -> new Data(r.code(), r.title(), r.category(), r.originalText(), r.acceptanceConditions()))
                .toList()));
        if (!input.previousItems().isEmpty()) {
            blocks.add(promptData.block("previous_design", input.previousItems()));
        }
        if (!input.unmappedCodes().isEmpty()) {
            blocks.add(promptData.block("unmapped_requirements", input.unmappedCodes()));
        }
        if (input.rejectionComment() != null) {
            blocks.add(promptData.block("rejection_comment", input.rejectionComment()));
        }
        if (input.additionalInstructions() != null) {
            blocks.add(promptData.block("additional_instructions", input.additionalInstructions()));
        }
        return new Prompt(shared.instructions(), String.join("\n\n", blocks));
    }

    @Override
    public String schema() {
        return shared.schema();
    }

    @Override
    public Class<Output> outputType() {
        return Output.class;
    }

    /** A requirement that no item covers is not an error; the traceability table shows it (REQ-013). */
    @Override
    public List<String> validateReferences(Input input, Output output) {
        Set<String> known = new HashSet<>();
        input.requirements().forEach(r -> known.add(r.code()));
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < output.items().size(); i++) {
            if (!known.containsAll(output.items().get(i).requirementCodes())) {
                errors.add("/items/" + i + "/requirement_codes: unknown requirement code");
            }
        }
        return errors;
    }

    /** A new document that becomes the current one. Item codes are numbered per type, in answer order. */
    @Override
    public void save(UUID projectId, UUID runId, Input input, Output output) {
        Instant now = clock.instant();
        DesignDocument document = shared.documents().save(new DesignDocument(
                workflow.designDeliverableId(projectId), runId, input.additionalInstructions(), now));
        Map<String, UUID> ids = new HashMap<>();
        input.requirements().forEach(r -> ids.put(r.code(), r.requirementId()));
        Map<ItemType, Integer> numbers = new HashMap<>();
        for (Item item : output.items()) {
            int number = numbers.merge(item.type(), 1, Integer::sum);
            DesignItem saved = shared.itemRepository().save(new DesignItem(document.getId(),
                    "DES-%s-%03d".formatted(item.type(), number), item.type(), item.title(), item.body(), now));
            item.requirementCodes().forEach(code -> shared.links()
                    .save(new DesignItemRequirement(saved.getId(), ids.get(code), now)));
        }
        workflow.changeCurrentDesign(projectId, document.getId());
    }
}
