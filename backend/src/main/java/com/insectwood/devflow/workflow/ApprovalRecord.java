package com.insectwood.devflow.workflow;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.insectwood.devflow.project.ProjectRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** DES-DB-012, append-only (NFR-002). The database triggers are the actual protection. */
@Entity
@Immutable
@Table(name = "approval_records")
public class ApprovalRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "deliverable_id", nullable = false)
    private UUID deliverableId;

    @Column(name = "round_no", nullable = false)
    private int roundNo;

    @Column(name = "design_document_id")
    private UUID designDocumentId;

    @Column(name = "step_no")
    private Integer stepNo;

    /** The role exercised at this step, not every role of the actor. */
    @Enumerated(EnumType.STRING)
    private ProjectRole role;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApprovalAction action;

    @Column(length = 1000)
    private String comment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ApprovalRecord() {
    }

    /** Takes the round and design document of the deliverable as it is before the transition. */
    ApprovalRecord(Deliverable deliverable, ApprovalAction action, Integer stepNo, ProjectRole role, UUID actorId,
            String comment, Instant now) {
        this.deliverableId = deliverable.getId();
        this.roundNo = deliverable.getRoundNo();
        this.designDocumentId = deliverable.getCurrentDesignDocumentId();
        this.action = action;
        this.stepNo = stepNo;
        this.role = role;
        this.actorId = actorId;
        this.comment = comment;
        // The database keeps microseconds
        this.createdAt = now.truncatedTo(ChronoUnit.MICROS);
    }

    public int getRoundNo() {
        return roundNo;
    }

    public UUID getDesignDocumentId() {
        return designDocumentId;
    }

    public Integer getStepNo() {
        return stepNo;
    }

    public ProjectRole getRole() {
        return role;
    }

    public UUID getActorId() {
        return actorId;
    }

    public ApprovalAction getAction() {
        return action;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
