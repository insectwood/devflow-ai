package com.insectwood.devflow.workflow;

import java.util.UUID;

import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** DES-DB-010. State transitions arrive in S6. */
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

    public DeliverableType getType() {
        return type;
    }

    public DeliverableStatus getStatus() {
        return status;
    }

    public Integer getCurrentStep() {
        return currentStep;
    }
}
