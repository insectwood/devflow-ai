package com.insectwood.devflow.requirement;

import static com.insectwood.devflow.common.InvalidFieldsException.field;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.common.TextRules;
import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableStatusPort;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.project.ProjectException.Reason;
import com.insectwood.devflow.project.ProjectService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** DES-API-016 to 019 (REQ-004). */
@Service
@EnableConfigurationProperties(RequirementProperties.class)
public class RequirementService {

    private static final int TITLE_MAX = 100;
    private static final int ORIGINAL_TEXT_MAX = 2000;

    public record Item(UUID id, String code, String title, RequirementCategory category, String originalText,
            List<String> acceptanceConditions, RequirementStatus status, Instant createdAt) {
    }

    private final RequirementRepository requirements;
    private final ProjectAccess access;
    private final ProjectService projects;
    private final DeliverableStatusPort deliverables;
    private final RequirementProperties properties;

    RequirementService(RequirementRepository requirements, ProjectAccess access, ProjectService projects,
            DeliverableStatusPort deliverables, RequirementProperties properties) {
        this.requirements = requirements;
        this.access = access;
        this.projects = projects;
        this.deliverables = deliverables;
        this.properties = properties;
    }

    /**
     * The project a requirement URL belongs to, for the access check. Empty for an unknown, deleted or
     * malformed ID.
     */
    @Transactional(readOnly = true)
    public Optional<UUID> findProjectId(String requirementId) {
        try {
            return requirements.findProjectId(UUID.fromString(requirementId));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** In number order. */
    @Transactional(readOnly = true)
    public List<Item> list(UUID projectId, UUID userId) {
        access.requireMember(projectId, userId);
        return read(projectId);
    }

    /**
     * The requirements in number order, for a module that has already checked the access. Like the two
     * changes below, only inside the caller's transaction.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Item> current(UUID projectId) {
        return read(projectId);
    }

    /** The numbers of every requirement ever registered, deleted ones included. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<UUID, String> codes(UUID projectId) {
        return requirements.findByProjectId(projectId).stream()
                .collect(Collectors.toMap(Requirement::getId, Requirement::getCode));
    }

    /** After an analysis (DES-FLW-002). Call only while holding the project lock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markAnalyzed(UUID projectId, List<UUID> requirementIds) {
        requirements.findByProjectIdAndDeletedAtIsNull(projectId).stream()
                .filter(requirement -> requirementIds.contains(requirement.getId()))
                .forEach(Requirement::markAnalyzed);
    }

    /** After the final approval (DES-FLW-004). Call only while holding the project lock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markApproved(UUID projectId) {
        requirements.findByProjectIdAndDeletedAtIsNull(projectId).forEach(Requirement::markApproved);
    }

    /** Adoption of candidates (REQ-006). Call only while holding the project lock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void replaceAcceptanceConditions(UUID projectId, Map<UUID, List<String>> conditions) {
        requirements.findByProjectIdAndDeletedAtIsNull(projectId).stream()
                .filter(requirement -> conditions.containsKey(requirement.getId()))
                .forEach(requirement -> requirement.adopt(conditions.get(requirement.getId())));
    }

    private List<Item> read(UUID projectId) {
        return requirements.findByProjectIdAndDeletedAtIsNull(projectId).stream()
                // Shorter codes first, so that REQ-1000 follows REQ-999
                .sorted(Comparator.<Requirement>comparingInt(r -> r.getCode().length())
                        .thenComparing(Requirement::getCode))
                .map(RequirementService::item)
                .toList();
    }

    @Transactional
    public Item create(UUID projectId, UUID userId, String title, String category, String originalText) {
        access.lockForChange(projectId, userId);
        Content content = validate(title, category, originalText);
        requireChangeable(projectId);
        if (requirements.countByProjectIdAndDeletedAtIsNull(projectId) >= properties.maxPerProject()) {
            throw new RequirementLimitException(properties.maxPerProject());
        }
        // Stable under the project lock
        String code = "REQ-%03d".formatted(requirements.countByProjectId(projectId) + 1);
        return item(requirements.save(new Requirement(projectId, code, content.title(), content.category(),
                content.originalText())));
    }

    /** Replaces the whole content. */
    @Transactional
    public Item update(UUID requirementId, UUID userId, String title, String category, String originalText) {
        Requirement requirement = lockAndRead(requirementId, userId);
        Content content = validate(title, category, originalText);
        requireChangeable(requirement.getProjectId());
        requirement.revise(content.title(), content.category(), content.originalText());
        return item(requirement);
    }

    @Transactional
    public void delete(UUID requirementId, UUID userId) {
        Requirement requirement = lockAndRead(requirementId, userId);
        requireChangeable(requirement.getProjectId());
        requirement.delete();
    }

    /** Reads the requirement only after the lock, so that a deletion made in the meantime is seen. */
    private Requirement lockAndRead(UUID requirementId, UUID userId) {
        UUID projectId = requirements.findProjectId(requirementId)
                .orElseThrow(() -> new ProjectException(Reason.NOT_FOUND));
        access.lockForChange(projectId, userId);
        return requirements.findByIdAndProjectIdAndDeletedAtIsNull(requirementId, projectId)
                .orElseThrow(() -> new ProjectException(Reason.NOT_FOUND));
    }

    /** DES-FLW-004 lock table and DES-FLW-001. Call only while holding the project lock. */
    private void requireChangeable(UUID projectId) {
        if (deliverables.findPhases(projectId).stream()
                .anyMatch(phase -> phase.type() == DeliverableType.REQUIREMENTS
                        && phase.status() != DeliverableStatus.DRAFT)) {
            throw new ProjectException(Reason.DELIVERABLE_LOCKED);
        }
        if (projects.hasActiveRun(projectId)) {
            throw new ProjectException(Reason.RUN_IN_PROGRESS);
        }
    }

    private static Item item(Requirement r) {
        return new Item(r.getId(), r.getCode(), r.getTitle(), r.getCategory(), r.getOriginalText(),
                r.getAcceptanceConditions(), r.getStatus(), r.getCreatedAt());
    }

    private record Content(String title, RequirementCategory category, String originalText) {
    }

    private static Content validate(String title, String category, String originalText) {
        String cleanTitle = title == null ? "" : title.strip();
        String cleanText = originalText == null ? "" : originalText.strip();
        Optional<RequirementCategory> parsed = Arrays.stream(RequirementCategory.values())
                .filter(value -> value.name().equals(category))
                .findFirst();
        List<InvalidFieldsException.Violation> invalid = new ArrayList<>();
        if (!isValid(cleanTitle, TITLE_MAX)) {
            invalid.add(field("title"));
        }
        if (parsed.isEmpty()) {
            invalid.add(field("category"));
        }
        if (!isValid(cleanText, ORIGINAL_TEXT_MAX)) {
            invalid.add(field("original_text"));
        }
        if (!invalid.isEmpty()) {
            throw new InvalidFieldsException(invalid);
        }
        return new Content(cleanTitle, parsed.get(), cleanText);
    }

    private static boolean isValid(String value, int max) {
        return !value.isEmpty() && TextRules.length(value) <= max && !TextRules.hasNul(value);
    }
}
