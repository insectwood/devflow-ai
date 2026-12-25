package com.insectwood.devflow.workflow;

import java.util.UUID;

import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.workflow.ApprovalException.Reason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * DES-DB-010. Holds the state transitions (DES-FLW-004, ADR-0003); a transition that is not allowed
 * throws. Who may act is decided by {@code ProjectAccess}, not here.
 */
@Entity
@Table(name = "deliverables")
public class Deliverable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private DeliverableType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliverableStatus status;

    @Column(name = "round_no", nullable = false)
    private int roundNo;

    @Column(name = "current_step")
    private Integer currentStep;

    @Column(name = "current_design_document_id")
    private UUID currentDesignDocumentId;

    @Version
    @Column(name = "row_version", nullable = false)
    private long rowVersion;

    protected Deliverable() {
    }

    Deliverable(UUID projectId, DeliverableType type) {
        this.projectId = projectId;
        this.type = type;
        this.status = DeliverableStatus.DRAFT;
        this.roundNo = 1;
    }

    /**
     * Segregation of duties: whoever approved the previous step of this round cannot approve the next
     * one, whatever role they use.
     *
     * @param previousApproverId the approver of the previous step in this round, null at step 1
     */
    static boolean breaksSegregationOfDuties(UUID actorId, UUID previousApproverId) {
        return actorId.equals(previousApproverId);
    }

    void requireSubmittable() {
        if (status != DeliverableStatus.DRAFT) {
            throw new ProjectException(ProjectException.Reason.DELIVERABLE_LOCKED);
        }
    }

    void requireInReview() {
        if (status != DeliverableStatus.IN_REVIEW) {
            throw new ApprovalException(Reason.NOT_IN_REVIEW);
        }
    }

    /** The design under review must stay the one that was submitted. */
    void changeDesign(UUID designDocumentId) {
        requireSubmittable();
        currentDesignDocumentId = designDocumentId;
    }

    void submit() {
        requireSubmittable();
        status = DeliverableStatus.IN_REVIEW;
        currentStep = 1;
    }

    /** Moves to the next step, or to APPROVED after the last of {@code stepCount} steps. */
    void approve(UUID actorId, UUID previousApproverId, int stepCount) {
        requireInReview();
        if (breaksSegregationOfDuties(actorId, previousApproverId)) {
            throw new ApprovalException(Reason.SEGREGATION_OF_DUTIES);
        }
        if (currentStep < stepCount) {
            currentStep++;
        } else {
            status = DeliverableStatus.APPROVED;
            currentStep = null;
        }
    }

    /** 差戻し: back to DRAFT and into a new round. */
    void reject() {
        requireInReview();
        status = DeliverableStatus.DRAFT;
        currentStep = null;
        roundNo++;
    }

    public UUID getId() {
        return id;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public DeliverableType getType() {
        return type;
    }

    public DeliverableStatus getStatus() {
        return status;
    }

    public int getRoundNo() {
        return roundNo;
    }

    public Integer getCurrentStep() {
        return currentStep;
    }

    public UUID getCurrentDesignDocumentId() {
        return currentDesignDocumentId;
    }

    public long getRowVersion() {
        return rowVersion;
    }
}
