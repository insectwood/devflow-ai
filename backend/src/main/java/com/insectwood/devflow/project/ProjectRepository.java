package com.insectwood.devflow.project;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ProjectRepository extends JpaRepository<Project, UUID> {

    /** The project row lock (basic design 2.3). Held until the transaction ends. */
    @Query(value = "SELECT id FROM projects WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<UUID> lockById(UUID id);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM projects
                           WHERE id = :id AND active_run_id IS NOT NULL AND active_run_expires_at > :now)
            """, nativeQuery = true)
    boolean hasActiveRun(UUID id, Instant now);
}
