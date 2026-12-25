package com.insectwood.devflow.requirement;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** DES-DB-007. Rows are never removed; deletion only sets {@code deletedAt}. */
@Entity
@Table(name = "requirements")
public class Requirement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(nullable = false, updatable = false, length = 10)
    private String code;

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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequirementStatus status;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Requirement() {
    }

    Requirement(UUID projectId, String code, String title, RequirementCategory category, String originalText) {
        this.projectId = projectId;
        this.code = code;
        this.title = title;
        this.category = category;
        this.originalText = originalText;
        this.acceptanceConditions = new ArrayList<>();
        this.status = RequirementStatus.DRAFT;
        this.createdAt = now();
    }

    /** A change of content invalidates the analysis result (DES-FLW-002). */
    void revise(String newTitle, RequirementCategory newCategory, String newOriginalText) {
        if (title.equals(newTitle) && category == newCategory && originalText.equals(newOriginalText)) {
            return;
        }
        title = newTitle;
        category = newCategory;
        originalText = newOriginalText;
        status = RequirementStatus.DRAFT;
        acceptanceConditions = new ArrayList<>();
    }

    void markAnalyzed() {
        status = RequirementStatus.ANALYZED;
    }

    void markApproved() {
        status = RequirementStatus.APPROVED;
    }

    /** Replaces all acceptance criteria with the adopted ones (REQ-006). */
    void adopt(List<String> conditions) {
        acceptanceConditions = new ArrayList<>(conditions);
    }

    void delete() {
        deletedAt = now();
    }

    // The database keeps microseconds
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    public RequirementCategory getCategory() {
        return category;
    }

    public String getOriginalText() {
        return originalText;
    }

    public List<String> getAcceptanceConditions() {
        return List.copyOf(acceptanceConditions);
    }

    public RequirementStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
