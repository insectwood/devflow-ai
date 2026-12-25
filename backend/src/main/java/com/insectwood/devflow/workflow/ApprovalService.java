package com.insectwood.devflow.workflow;

import static com.insectwood.devflow.common.InvalidFieldsException.field;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.common.TextRules;
import com.insectwood.devflow.project.ApprovalRouteService;
import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.project.ProjectRole;
import com.insectwood.devflow.project.ProjectService;
import com.insectwood.devflow.requirement.RequirementService;
import com.insectwood.devflow.workflow.ApprovalException.Reason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * DES-API-026 to 028 (REQ-007). Each operation is one transaction that checks in the order of the
 * detail design; a refusal changes nothing. The deliverable is read for the first time after the project
 * lock, because an entity read before it would be reused and hide what happened while waiting.
 */
@Service
public class ApprovalService {

    private static final int COMMENT_MAX = 1000;

    private final DeliverableRepository deliverables;
    private final ApprovalRecordRepository records;
    private final SnapshotItemRepository snapshots;
    private final SubmissionCheck submissionCheck;
    private final ApprovalQueryService query;
    private final ProjectAccess access;
    private final ProjectService projects;
    private final ApprovalRouteService routes;
    private final RequirementService requirements;
    private final Clock clock;

    ApprovalService(DeliverableRepository deliverables, ApprovalRecordRepository records,
            SnapshotItemRepository snapshots, SubmissionCheck submissionCheck, ApprovalQueryService query,
            ProjectAccess access, ProjectService projects, ApprovalRouteService routes,
            RequirementService requirements, Clock clock) {
        this.deliverables = deliverables;
        this.records = records;
        this.snapshots = snapshots;
        this.submissionCheck = submissionCheck;
        this.query = query;
        this.access = access;
        this.projects = projects;
        this.routes = routes;
        this.requirements = requirements;
        this.clock = clock;
    }

    @Transactional
    public ApprovalQueryService.Detail submit(UUID deliverableId, UUID userId, Long rowVersion) {
        UUID projectId = projectOf(deliverableId);
        access.lockForChange(projectId, userId);
        validate(rowVersion, null, false);
        Deliverable deliverable = current(deliverableId, rowVersion);
        deliverable.requireSubmittable();
        if (projects.hasActiveRun(projectId)) {
            throw new ProjectException(ProjectException.Reason.RUN_IN_PROGRESS);
        }
        List<RequirementService.Item> items = deliverable.getType() == DeliverableType.REQUIREMENTS
                ? requirements.current(projectId)
                : List.of();
        var missing = submissionCheck.missing(deliverable, routes.steps(projectId, deliverable.getType()), items);
        if (!missing.isEmpty()) {
            throw new ApprovalException(Reason.SUBMIT_PRECONDITION_FAILED, Map.of("missing", missing));
        }
        Instant now = clock.instant();
        records.save(new ApprovalRecord(deliverable, ApprovalAction.SUBMIT, null, null, userId, null, now));
        items.forEach(item -> snapshots.save(new SnapshotItem(deliverable, item, now)));
        deliverable.submit();
        return changed(deliverable, userId);
    }

    @Transactional
    public ApprovalQueryService.Detail approve(UUID deliverableId, UUID userId, Long rowVersion, String comment) {
        UUID projectId = projectOf(deliverableId);
        Set<ProjectRole> myRoles = access.lockForApproval(projectId, userId);
        String text = validate(rowVersion, comment, false);
        Deliverable deliverable = current(deliverableId, rowVersion);
        deliverable.requireInReview();
        List<ProjectRole> steps = routes.steps(projectId, deliverable.getType());
        int stepNo = deliverable.getCurrentStep();
        ProjectRole role = steps.get(stepNo - 1);
        access.requireStepRole(myRoles, role);
        UUID previousApprover = records.findApprover(deliverableId, deliverable.getRoundNo(), stepNo - 1)
                .orElse(null);
        ApprovalRecord record = new ApprovalRecord(deliverable, ApprovalAction.APPROVE, stepNo, role, userId, text,
                clock.instant());
        deliverable.approve(userId, previousApprover, steps.size());
        records.save(record);
        if (deliverable.getStatus() == DeliverableStatus.APPROVED
                && deliverable.getType() == DeliverableType.REQUIREMENTS) {
            requirements.markApproved(projectId);
        }
        return changed(deliverable, userId);
    }

    /** Segregation of duties does not apply: whoever finds a problem must be able to stop the process. */
    @Transactional
    public ApprovalQueryService.Detail reject(UUID deliverableId, UUID userId, Long rowVersion, String comment) {
        UUID projectId = projectOf(deliverableId);
        Set<ProjectRole> myRoles = access.lockForApproval(projectId, userId);
        String text = validate(rowVersion, comment, true);
        Deliverable deliverable = current(deliverableId, rowVersion);
        deliverable.requireInReview();
        int stepNo = deliverable.getCurrentStep();
        ProjectRole role = routes.steps(projectId, deliverable.getType()).get(stepNo - 1);
        access.requireStepRole(myRoles, role);
        records.save(new ApprovalRecord(deliverable, ApprovalAction.REJECT, stepNo, role, userId, text,
                clock.instant()));
        deliverable.reject();
        return changed(deliverable, userId);
    }

    private UUID projectOf(UUID deliverableId) {
        return deliverables.findProjectId(deliverableId)
                .orElseThrow(() -> new ProjectException(ProjectException.Reason.NOT_FOUND));
    }

    /** The deliverable as it is now, if it is still the version the screen showed. */
    private Deliverable current(UUID deliverableId, long rowVersion) {
        Deliverable deliverable = deliverables.findById(deliverableId).orElseThrow();
        if (deliverable.getRowVersion() != rowVersion) {
            throw new ApprovalException(Reason.CONCURRENT_UPDATE);
        }
        return deliverable;
    }

    /** Returns the trimmed comment, null when there is none. */
    private static String validate(Long rowVersion, String comment, boolean commentRequired) {
        String text = comment == null ? "" : comment.strip();
        List<InvalidFieldsException.Violation> invalid = new ArrayList<>();
        if (rowVersion == null) {
            invalid.add(field("row_version"));
        }
        if (commentRequired && text.isEmpty() || TextRules.length(text) > COMMENT_MAX || TextRules.hasNul(text)) {
            invalid.add(field("comment"));
        }
        if (!invalid.isEmpty()) {
            throw new InvalidFieldsException(invalid);
        }
        return text.isEmpty() ? null : text;
    }

    /** Writes the transition first, so that the answer carries the new row version. */
    private ApprovalQueryService.Detail changed(Deliverable deliverable, UUID userId) {
        deliverables.flush();
        return query.describe(deliverable, access.requireMember(deliverable.getProjectId(), userId), userId);
    }
}
