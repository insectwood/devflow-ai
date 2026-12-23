package com.insectwood.devflow.project;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** DES-DB-004. */
@Entity
@Table(name = "approval_routes")
public class ApprovalRoute {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "deliverable_type", nullable = false, updatable = false)
    private DeliverableType deliverableType;

    protected ApprovalRoute() {
    }

    ApprovalRoute(UUID projectId, DeliverableType deliverableType) {
        this.projectId = projectId;
        this.deliverableType = deliverableType;
    }

    public UUID getId() {
        return id;
    }
}
