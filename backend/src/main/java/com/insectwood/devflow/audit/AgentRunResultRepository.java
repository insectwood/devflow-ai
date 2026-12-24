package com.insectwood.devflow.audit;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Insert and read only (basic design 5.4). */
interface AgentRunResultRepository extends Repository<AgentRunResult, UUID> {

    AgentRunResult save(AgentRunResult result);

    List<AgentRunResult> findByAgentRunIdIn(Collection<UUID> agentRunIds);
}
