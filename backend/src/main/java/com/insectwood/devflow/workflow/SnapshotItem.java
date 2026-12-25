package com.insectwood.devflow.workflow;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.requirement.RequirementCategory;
import com.insectwood.devflow.requirement.RequirementService;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** DES-DB-011: one requirement as it was submitted. Append-only (NFR-002). */
@Entity
@Immutable
@Table(name = "deliverable_snapshot_items")
public class SnapshotItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "deliverable_id", nullable = false)
    private UUID deliverableId;

    @Column(name = "round_no", nullable = false)
    private int roundNo;

    @Column(name = "requirement_id", nullable = false)
    private UUID requirementId;

    @Column(nullable = false, length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequirementCategory category;

    @Column(name = "original_text", nullable = false, length = 2000)
    private String originalText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "acceptance_conditions", nullable = false)
    private List<String> acceptanceConditions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SnapshotItem() {
    }

    SnapshotItem(Deliverable deliverable, RequirementService.Item requirement, Instant now) {
        this.deliverableId = deliverable.getId();
        this.roundNo = deliverable.getRoundNo();
        this.requirementId = requirement.id();
        this.title = requirement.title();
        this.category = requirement.category();
        this.originalText = requirement.originalText();
        this.acceptanceConditions = requirement.acceptanceConditions();
        this.createdAt = now.truncatedTo(ChronoUnit.MICROS);
    }

    UUID getRequirementId() {
        return requirementId;
    }

    String getTitle() {
        return title;
    }

    RequirementCategory getCategory() {
        return category;
    }

    String getOriginalText() {
        return originalText;
    }

    List<String> getAcceptanceConditions() {
        return List.copyOf(acceptanceConditions);
    }
}
