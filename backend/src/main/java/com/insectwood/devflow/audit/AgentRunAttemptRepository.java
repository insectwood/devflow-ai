package com.insectwood.devflow.audit;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Insert and read only (basic design 5.4). */
interface AgentRunAttemptRepository extends Repository<AgentRunAttempt, UUID> {

    AgentRunAttempt save(AgentRunAttempt attempt);

    List<AgentRunAttempt> findByAgentRunIdInOrderByAttemptNo(Collection<UUID> agentRunIds);

    @Query("""
            SELECT count(a) FROM AgentRunAttempt a, AgentRun r
            WHERE a.agentRunId = r.id AND r.projectId = :projectId
              AND a.startedAt >= :from AND a.startedAt < :until
            """)
    long countByProject(UUID projectId, Instant from, Instant until);
}
