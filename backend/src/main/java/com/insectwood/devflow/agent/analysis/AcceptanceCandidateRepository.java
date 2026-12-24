package com.insectwood.devflow.agent.analysis;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Insert and read only. */
interface AcceptanceCandidateRepository extends Repository<AcceptanceCandidate, UUID> {

    AcceptanceCandidate save(AcceptanceCandidate candidate);

    List<AcceptanceCandidate> findByAgentRunIdOrderBySeq(UUID agentRunId);

    List<AcceptanceCandidate> findByAgentRunIdIn(Collection<UUID> agentRunIds);
}
