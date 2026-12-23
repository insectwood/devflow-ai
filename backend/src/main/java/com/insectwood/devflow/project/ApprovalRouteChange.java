package com.insectwood.devflow.project;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** DES-DB-006, append-only (NFR-002). The database triggers are the actual protection. */
@Entity
@Immutable
@Table(name = "approval_route_changes")
public class ApprovalRouteChange {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "route_id", nullable = false)
    private UUID routeId;

    @Column(name = "changed_by", nullable = false)
    private UUID changedBy;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_steps", nullable = false)
    private List<String> beforeSteps;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_steps", nullable = false)
    private List<String> afterSteps;

    protected ApprovalRouteChange() {
    }

    ApprovalRouteChange(UUID routeId, UUID changedBy, List<ProjectRole> before, List<ProjectRole> after) {
        this.routeId = routeId;
        this.changedBy = changedBy;
        this.beforeSteps = before.stream().map(Enum::name).toList();
        this.afterSteps = after.stream().map(Enum::name).toList();
    }
}
