package com.insectwood.devflow.requirement;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface RequirementRepository extends JpaRepository<Requirement, UUID> {

    /**
     * The only query without a project filter: it finds the project of an ID-only URL. It selects no
     * entity, so nothing read before the project lock is reused after it.
     */
    @Query("SELECT r.projectId FROM Requirement r WHERE r.id = :id AND r.deletedAt IS NULL")
    Optional<UUID> findProjectId(UUID id);

    List<Requirement> findByProjectIdAndDeletedAtIsNull(UUID projectId);

    /** Includes deleted rows, for the numbers that old analysis results refer to. */
    List<Requirement> findByProjectId(UUID projectId);

    Optional<Requirement> findByIdAndProjectIdAndDeletedAtIsNull(UUID id, UUID projectId);

    long countByProjectIdAndDeletedAtIsNull(UUID projectId);

    /** Includes deleted rows: their numbers are not used again. */
    long countByProjectId(UUID projectId);
}
