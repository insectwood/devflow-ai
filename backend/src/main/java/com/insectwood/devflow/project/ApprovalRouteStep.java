package com.insectwood.devflow.project;

import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** DES-DB-005. */
@Entity
@Table(name = "approval_route_steps")
public class ApprovalRouteStep {

    @Embeddable
    public record Key(@Column(name = "route_id") UUID routeId, @Column(name = "step_no") int stepNo)
            implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_role", nullable = false)
    private ProjectRole requiredRole;

    protected ApprovalRouteStep() {
    }

    ApprovalRouteStep(UUID routeId, int stepNo, ProjectRole requiredRole) {
        this.id = new Key(routeId, stepNo);
        this.requiredRole = requiredRole;
    }

    public ProjectRole getRequiredRole() {
        return requiredRole;
    }
}
