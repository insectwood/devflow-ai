package com.insectwood.devflow.agent.analysis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.insectwood.devflow.agent.Agent;
import com.insectwood.devflow.agent.GateViolation;
import com.insectwood.devflow.agent.Prompt;
import com.insectwood.devflow.agent.PromptData;
import com.insectwood.devflow.audit.AgentType;
import com.insectwood.devflow.common.TextRules;
import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableStatusPort;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.requirement.RequirementCategory;
import com.insectwood.devflow.requirement.RequirementService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** The requirement analysis agent (REQ-005, DES-FLW-002). It always reads every requirement. */
@Component
class RequirementAnalysisAgent implements Agent<RequirementAnalysisAgent.Input, RequirementAnalysisAgent.Output> {

    static final String PURPOSE = "REQUIREMENT_ANALYSIS";

    private static final String PROMPT_PATH = "prompts/requirement-analysis.md";

    /** The leading comment of the prompt file: version and history, not sent to the model. */
    private static final Pattern HEADER = Pattern.compile("\\A<!--(.*?)-->\\s*", Pattern.DOTALL);
    private static final Pattern VERSION = Pattern.compile("^Version: (\\S+)$", Pattern.MULTILINE);

    record Input(List<RequirementService.Item> requirements) {
    }

    record Finding(FindingKind kind, Severity severity, String description, List<String> requirementCodes) {
    }

    record Candidate(String requirementCode, String text) {
    }

    record Output(List<Finding> findings, List<Candidate> acceptanceCandidates, List<String> checkedPerspectives) {
    }

    /** What the model sees of a requirement. */
    private record Data(String code, String title, RequirementCategory category, String originalText) {
    }

    private final RequirementService requirements;
    private final DeliverableStatusPort deliverables;
    private final PromptData promptData;
    private final AnalysisFindingRepository findings;
    private final AcceptanceCandidateRepository candidates;
    private final String instructions;
    private final String promptVersion;
    private final String schema = resource("schemas/requirement-analysis.schema.json");

    @Autowired
    RequirementAnalysisAgent(RequirementService requirements, DeliverableStatusPort deliverables,
            PromptData promptData, AnalysisFindingRepository findings, AcceptanceCandidateRepository candidates) {
        this(requirements, deliverables, promptData, findings, candidates, PROMPT_PATH);
    }

    /** @param promptPath on the classpath. Only the evaluation passes another one, from a test (DES-FLW-007). */
    RequirementAnalysisAgent(RequirementService requirements, DeliverableStatusPort deliverables,
            PromptData promptData, AnalysisFindingRepository findings, AcceptanceCandidateRepository candidates,
            String promptPath) {
        this.requirements = requirements;
        this.deliverables = deliverables;
        this.promptData = promptData;
        this.findings = findings;
        this.candidates = candidates;

        String file = resource(promptPath).replace("\r\n", "\n");
        Matcher header = HEADER.matcher(file);
        Matcher version = header.find() ? VERSION.matcher(header.group(1)) : null;
        if (version == null || !version.find()) {
            throw new IllegalStateException("The analysis prompt has no version header");
        }
        this.promptVersion = version.group(1);
        this.instructions = file.substring(header.end()).strip();
    }

    @Override
    public AgentType type() {
        return AgentType.REQUIREMENT;
    }

    @Override
    public String purpose() {
        return PURPOSE;
    }

    @Override
    public Input readInput(UUID projectId) {
        if (deliverables.findPhases(projectId).stream()
                .anyMatch(phase -> phase.type() == DeliverableType.REQUIREMENTS
                        && phase.status() != DeliverableStatus.DRAFT)) {
            throw new ProjectException(ProjectException.Reason.DELIVERABLE_LOCKED);
        }
        List<RequirementService.Item> found = requirements.current(projectId);
        if (found.isEmpty()) {
            throw new AnalysisException(AnalysisException.Reason.NO_REQUIREMENTS);
        }
        return new Input(found);
    }

    @Override
    public String inputSummary(Input input) {
        List<RequirementService.Item> found = input.requirements();
        int characters = found.stream()
                .mapToInt(r -> TextRules.length(r.title()) + TextRules.length(r.originalText()))
                .sum();
        return "プロンプト%s、要件%d件（%s〜%s）、%s文字".formatted(promptVersion, found.size(), found.get(0).code(),
                found.get(found.size() - 1).code(), NumberFormat.getIntegerInstance(Locale.JAPAN).format(characters));
    }

    @Override
    public Optional<GateViolation> checkGate(UUID projectId) {
        // Requirements are the first phase
        return Optional.empty();
    }

    @Override
    public Prompt prompt(Input input) {
        List<Data> data = input.requirements().stream()
                .map(r -> new Data(r.code(), r.title(), r.category(), r.originalText()))
                .toList();
        return new Prompt(instructions, promptData.block("requirements", data));
    }

    @Override
    public String schema() {
        return schema;
    }

    @Override
    public Class<Output> outputType() {
        return Output.class;
    }

    /**
     * The missing codes are one error and come first, so that all of them reach the retry prompt,
     * which carries at most ten errors. Codes made up by the model are not quoted.
     */
    @Override
    public List<String> validateReferences(Input input, Output output) {
        Set<String> known = new HashSet<>();
        input.requirements().forEach(r -> known.add(r.code()));
        List<String> errors = new ArrayList<>();

        Set<String> covered = new HashSet<>();
        output.acceptanceCandidates().forEach(c -> covered.add(c.requirementCode()));
        List<String> missing = input.requirements().stream()
                .map(RequirementService.Item::code)
                .filter(code -> !covered.contains(code))
                .toList();
        if (!missing.isEmpty()) {
            errors.add("/acceptance_candidates: no candidate for " + String.join(", ", missing));
        }

        for (int i = 0; i < output.acceptanceCandidates().size(); i++) {
            if (!known.contains(output.acceptanceCandidates().get(i).requirementCode())) {
                errors.add("/acceptance_candidates/" + i + "/requirement_code: unknown requirement code");
            }
        }
        for (int i = 0; i < output.findings().size(); i++) {
            if (!known.containsAll(output.findings().get(i).requirementCodes())) {
                errors.add("/findings/" + i + "/requirement_codes: unknown requirement code");
            }
        }
        return errors;
    }

    /** Saves the result and marks every analyzed requirement. Adopted criteria stay as they are. */
    @Override
    public void save(UUID projectId, UUID runId, Input input, Output output) {
        for (int i = 0; i < output.findings().size(); i++) {
            Finding f = output.findings().get(i);
            findings.save(new AnalysisFinding(runId, i + 1, f.kind(), f.severity(), f.description(),
                    f.requirementCodes()));
        }
        Map<String, UUID> ids = new HashMap<>();
        input.requirements().forEach(r -> ids.put(r.code(), r.id()));
        for (int i = 0; i < output.acceptanceCandidates().size(); i++) {
            Candidate c = output.acceptanceCandidates().get(i);
            candidates.save(new AcceptanceCandidate(runId, i + 1, ids.get(c.requirementCode()), c.text()));
        }
        requirements.markAnalyzed(projectId, input.requirements().stream().map(RequirementService.Item::id).toList());
    }

    private static String resource(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
