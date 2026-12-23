package com.insectwood.devflow.project;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** DES-DB-003. One row per role, so one user can hold several roles. */
@Entity
@Table(name = "project_members")
public class ProjectMember {

    @Embeddable
    public record Key(
            @Column(name = "project_id") UUID projectId,
            @Column(name = "user_id") UUID userId,
            @Enumerated(EnumType.STRING) @Column(name = "role") ProjectRole role) implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected ProjectMember() {
    }

    ProjectMember(UUID projectId, UUID userId, ProjectRole role) {
        this.id = new Key(projectId, userId, role);
    }

    public Key getId() {
        return id;
    }
}
