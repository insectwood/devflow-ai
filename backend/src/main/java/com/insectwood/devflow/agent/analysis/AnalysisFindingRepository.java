package com.insectwood.devflow.agent.analysis;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Insert and read only. */
interface AnalysisFindingRepository extends Repository<AnalysisFinding, UUID> {

    AnalysisFinding save(AnalysisFinding finding);

    List<AnalysisFinding> findByAgentRunIdOrderBySeq(UUID agentRunId);

    List<AnalysisFinding> findByAgentRunIdIn(Collection<UUID> agentRunIds);
}
