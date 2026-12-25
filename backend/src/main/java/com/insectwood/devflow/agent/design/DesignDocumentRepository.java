package com.insectwood.devflow.agent.design;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Insert and read only. */
interface DesignDocumentRepository extends Repository<DesignDocument, UUID> {

    DesignDocument save(DesignDocument document);

    Optional<DesignDocument> findById(UUID id);

    Optional<DesignDocument> findByAgentRunId(UUID agentRunId);
}
