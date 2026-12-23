package com.insectwood.devflow.project;

import java.util.List;
import java.util.UUID;

/** What the project module needs from deliverables. Implemented by the workflow module. */
public interface DeliverableStatusPort {

    record Phase(DeliverableType type, DeliverableStatus status, Integer currentStep) {
    }

    /** Creates one DRAFT deliverable per phase, in the caller's transaction. */
    void createInitial(UUID projectId);

    /** Ordered by phase. */
    List<Phase> findPhases(UUID projectId);
}
