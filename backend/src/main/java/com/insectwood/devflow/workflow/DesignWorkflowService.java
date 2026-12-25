package com.insectwood.devflow.workflow;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.requirement.RequirementCategory;
import com.insectwood.devflow.requirement.RequirementService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * What design generation needs from the workflow (DES-FLW-005). The workflow knows the current design
 * document only by its ID; the content belongs to the caller. Every method needs the caller's
 * transaction, and the caller has checked the access.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class DesignWorkflowService {

    /** A requirement as it was approved, not as it is now. */
    public record ApprovedRequirement(UUID requirementId, String code, String title, RequirementCategory category,
            String originalText, List<String> acceptanceConditions) {
    }

    private final DeliverableRepository deliverables;
    private final SnapshotItemRepository snapshots;
    private final ApprovalRecordRepository records;
    private final RequirementService requirements;

    DesignWorkflowService(DeliverableRepository deliverables, SnapshotItemRepository snapshots,
            ApprovalRecordRepository records, RequirementService requirements) {
        this.deliverables = deliverables;
        this.snapshots = snapshots;
        this.records = records;
        this.requirements = requirements;
    }

    /** @throws com.insectwood.devflow.project.ProjectException when the basic design is locked */
    public void requireChangeable(UUID projectId) {
        of(projectId, DeliverableType.BASIC_DESIGN).requireSubmittable();
    }

    /**
     * The snapshot of the approved round, in number order; empty while the requirements are not approved.
     * The snapshot holds no number, so it is taken from the requirement, whose number never changes.
     */
    public List<ApprovedRequirement> approvedRequirements(UUID projectId) {
        Deliverable approved = of(projectId, DeliverableType.REQUIREMENTS);
        if (approved.getStatus() != DeliverableStatus.APPROVED) {
            return List.of();
        }
        Map<UUID, String> codes = requirements.codes(projectId);
        return snapshots.findByDeliverableIdAndRoundNo(approved.getId(), approved.getRoundNo()).stream()
                .map(item -> new ApprovedRequirement(item.getRequirementId(), codes.get(item.getRequirementId()),
                        item.getTitle(), item.getCategory(), item.getOriginalText(), item.getAcceptanceConditions()))
                // Shorter codes first, so that REQ-1000 follows REQ-999
                .sorted(Comparator.<ApprovedRequirement>comparingInt(r -> r.code().length())
                        .thenComparing(ApprovedRequirement::code))
                .toList();
    }

    /** The comment that rejected the basic design in the round just before the current one, if any. */
    public Optional<String> previousRejectionComment(UUID projectId) {
        Deliverable design = of(projectId, DeliverableType.BASIC_DESIGN);
        return records.findRejectionComment(design.getId(), design.getRoundNo() - 1);
    }

    public Optional<UUID> currentDesignDocumentId(UUID projectId) {
        return Optional.ofNullable(of(projectId, DeliverableType.BASIC_DESIGN).getCurrentDesignDocumentId());
    }

    public UUID designDeliverableId(UUID projectId) {
        return of(projectId, DeliverableType.BASIC_DESIGN).getId();
    }

    /** Makes a saved document the current one. Call only while holding the project lock. */
    public void changeCurrentDesign(UUID projectId, UUID designDocumentId) {
        of(projectId, DeliverableType.BASIC_DESIGN).changeDesign(designDocumentId);
    }

    private Deliverable of(UUID projectId, DeliverableType type) {
        return deliverables.findByProjectId(projectId).stream()
                .filter(d -> d.getType() == type)
                .findFirst()
                .orElseThrow();
    }
}
