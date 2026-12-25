package com.insectwood.devflow.workflow;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.insectwood.devflow.auth.UserDirectory;
import com.insectwood.devflow.project.ApprovalRouteService;
import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.project.ProjectRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** DES-API-024, 025, 029 and the phase gate (REQ-009, REQ-010). */
@Service
public class ApprovalQueryService {

    public record Summary(UUID id, DeliverableType type, DeliverableStatus status, int roundNo,
            Integer currentStep) {
    }

    /** {@code approvedBy} is a display name; it and {@code approvedAt} are null until the step is approved. */
    public record Step(int stepNo, ProjectRole requiredRole, String approvedBy, Instant approvedAt) {
    }

    public record Detail(UUID id, UUID projectId, DeliverableType type, DeliverableStatus status, int roundNo,
            Integer currentStep, long rowVersion, UUID currentDesignDocumentId, List<Step> steps,
            List<ProjectRole> remainingSteps, List<ApprovalAction> availableActions, String approveBlockedBy) {
    }

    public record HistoryEntry(int roundNo, ApprovalAction action, Integer stepNo, ProjectRole role,
            String actorName, String comment, UUID designDocumentId, Instant createdAt) {
    }

    public enum GateReason {
        NOT_SUBMITTED, IN_REVIEW
    }

    /** {@code reason} is null and nothing remains when the gate is passed. */
    public record Gate(boolean passed, GateReason reason, List<ProjectRole> remainingSteps) {
    }

    private final DeliverableRepository deliverables;
    private final ApprovalRecordRepository records;
    private final ProjectAccess access;
    private final ApprovalRouteService routes;
    private final UserDirectory users;

    ApprovalQueryService(DeliverableRepository deliverables, ApprovalRecordRepository records, ProjectAccess access,
            ApprovalRouteService routes, UserDirectory users) {
        this.deliverables = deliverables;
        this.records = records;
        this.access = access;
        this.routes = routes;
        this.users = users;
    }

    /** The project of a deliverable URL, empty for an unknown or malformed ID. */
    @Transactional(readOnly = true)
    public Optional<UUID> findProjectId(String deliverableId) {
        try {
            return deliverables.findProjectId(UUID.fromString(deliverableId));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** In phase order. */
    @Transactional(readOnly = true)
    public List<Summary> list(UUID projectId, UUID userId) {
        access.requireMember(projectId, userId);
        return deliverables.findByProjectId(projectId).stream()
                .sorted(Comparator.comparing(Deliverable::getType))
                .map(d -> new Summary(d.getId(), d.getType(), d.getStatus(), d.getRoundNo(), d.getCurrentStep()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Detail get(UUID deliverableId, UUID userId) {
        Deliverable deliverable = read(deliverableId);
        return describe(deliverable, access.requireMember(deliverable.getProjectId(), userId), userId);
    }

    /** Oldest first. */
    @Transactional(readOnly = true)
    public List<HistoryEntry> history(UUID deliverableId, UUID userId) {
        access.requireMember(read(deliverableId).getProjectId(), userId);
        List<ApprovalRecord> history = records.findHistory(deliverableId);
        Map<UUID, String> names = names(history);
        return history.stream()
                .map(r -> new HistoryEntry(r.getRoundNo(), r.getAction(), r.getStepNo(), r.getRole(),
                        names.get(r.getActorId()), r.getComment(), r.getDesignDocumentId(), r.getCreatedAt()))
                .toList();
    }

    /**
     * Whether the requirements are approved, which AI design generation requires (REQ-009). For a caller
     * that has already checked the access.
     */
    @Transactional(readOnly = true)
    public Gate requirementsGate(UUID projectId) {
        Deliverable requirements = deliverables.findByProjectId(projectId).stream()
                .filter(d -> d.getType() == DeliverableType.REQUIREMENTS)
                .findFirst()
                .orElseThrow();
        if (requirements.getStatus() == DeliverableStatus.APPROVED) {
            return new Gate(true, null, List.of());
        }
        GateReason reason = requirements.getStatus() == DeliverableStatus.IN_REVIEW
                ? GateReason.IN_REVIEW
                : GateReason.NOT_SUBMITTED;
        return new Gate(false, reason, remaining(steps(requirements, records.findHistory(requirements.getId()))));
    }

    /** The detail as one member sees it. */
    Detail describe(Deliverable deliverable, Set<ProjectRole> myRoles, UUID userId) {
        List<ApprovalRecord> history = records.findHistory(deliverable.getId());
        List<Step> steps = steps(deliverable, history);
        List<ApprovalAction> actions = new ArrayList<>();
        String blockedBy = null;
        if (deliverable.getStatus() == DeliverableStatus.DRAFT && ProjectAccess.maySubmit(myRoles)) {
            actions.add(ApprovalAction.SUBMIT);
        }
        if (deliverable.getStatus() == DeliverableStatus.IN_REVIEW) {
            int stepNo = deliverable.getCurrentStep();
            if (ProjectAccess.holdsStepRole(myRoles, steps.get(stepNo - 1).requiredRole())) {
                UUID previous = records.findApprover(deliverable.getId(), deliverable.getRoundNo(), stepNo - 1)
                        .orElse(null);
                if (Deliverable.breaksSegregationOfDuties(userId, previous)) {
                    blockedBy = ApprovalException.Reason.SEGREGATION_OF_DUTIES.name();
                } else {
                    actions.add(ApprovalAction.APPROVE);
                }
                actions.add(ApprovalAction.REJECT);
            }
        }
        return new Detail(deliverable.getId(), deliverable.getProjectId(), deliverable.getType(),
                deliverable.getStatus(), deliverable.getRoundNo(), deliverable.getCurrentStep(),
                deliverable.getRowVersion(), deliverable.getCurrentDesignDocumentId(), steps, remaining(steps),
                actions, blockedBy);
    }

    /**
     * The progress of the current round. After the final approval the steps come from the records,
     * because the route can be changed from then on.
     */
    private List<Step> steps(Deliverable deliverable, List<ApprovalRecord> history) {
        Map<Integer, ApprovalRecord> approvals = history.stream()
                .filter(r -> r.getRoundNo() == deliverable.getRoundNo() && r.getAction() == ApprovalAction.APPROVE)
                .collect(Collectors.toMap(ApprovalRecord::getStepNo, Function.identity()));
        Map<UUID, String> names = names(approvals.values().stream().toList());
        if (deliverable.getStatus() == DeliverableStatus.APPROVED) {
            return approvals.values().stream()
                    .sorted(Comparator.comparing(ApprovalRecord::getStepNo))
                    .map(r -> step(r.getStepNo(), r.getRole(), r, names))
                    .toList();
        }
        List<ProjectRole> route = routes.steps(deliverable.getProjectId(), deliverable.getType());
        return IntStream.rangeClosed(1, route.size())
                .mapToObj(no -> step(no, route.get(no - 1), approvals.get(no), names))
                .toList();
    }

    private static Step step(int stepNo, ProjectRole role, ApprovalRecord approval, Map<UUID, String> names) {
        return approval == null
                ? new Step(stepNo, role, null, null)
                : new Step(stepNo, role, names.get(approval.getActorId()), approval.getCreatedAt());
    }

    private static List<ProjectRole> remaining(List<Step> steps) {
        return steps.stream().filter(s -> Objects.isNull(s.approvedAt())).map(Step::requiredRole).toList();
    }

    private Map<UUID, String> names(List<ApprovalRecord> history) {
        return users.displayNames(history.stream().map(ApprovalRecord::getActorId).distinct().toList());
    }

    private Deliverable read(UUID deliverableId) {
        return deliverables.findById(deliverableId)
                .orElseThrow(() -> new ProjectException(ProjectException.Reason.NOT_FOUND));
    }
}
