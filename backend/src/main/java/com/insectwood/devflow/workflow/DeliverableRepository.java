package com.insectwood.devflow.workflow;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface DeliverableRepository extends JpaRepository<Deliverable, UUID> {

    List<Deliverable> findByProjectId(UUID projectId);

    /**
     * Finds the project of an ID-only URL. It selects no entity, so nothing read before the project lock
     * is reused after it.
     */
    @Query("SELECT d.projectId FROM Deliverable d WHERE d.id = :id")
    Optional<UUID> findProjectId(UUID id);
}
