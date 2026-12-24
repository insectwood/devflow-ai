package com.insectwood.devflow.audit;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Insert and read only (basic design 5.4). */
interface AgentRunRepository extends Repository<AgentRun, UUID> {

    AgentRun save(AgentRun run);

    Optional<AgentRun> findById(UUID id);

    /** The only query without a project filter: it finds the project of an ID-only URL. */
    @Query("SELECT r.projectId FROM AgentRun r WHERE r.id = :id")
    Optional<UUID> findProjectId(UUID id);

    List<AgentRun> findByProjectIdOrderByStartedAtDescIdDesc(UUID projectId);

    @Query("""
            SELECT r FROM AgentRun r, AgentRunResult res
            WHERE res.agentRunId = r.id AND res.status = com.insectwood.devflow.audit.RunStatus.SUCCEEDED
              AND r.projectId = :projectId AND r.purpose = :purpose
            ORDER BY r.startedAt DESC, r.id DESC
            """)
    List<AgentRun> findSucceeded(UUID projectId, String purpose);
}
