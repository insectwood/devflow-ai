package com.insectwood.devflow.workflow;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.project.DeliverableStatusPort;
import com.insectwood.devflow.project.DeliverableType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliverableService implements DeliverableStatusPort {

    private final DeliverableRepository deliverables;

    DeliverableService(DeliverableRepository deliverables) {
        this.deliverables = deliverables;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void createInitial(UUID projectId) {
        deliverables.saveAll(Arrays.stream(DeliverableType.values())
                .map(type -> new Deliverable(projectId, type))
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Phase> findPhases(UUID projectId) {
        return deliverables.findByProjectId(projectId).stream()
                .sorted(Comparator.comparing(Deliverable::getType))
                .map(d -> new Phase(d.getType(), d.getStatus(), d.getCurrentStep()))
                .toList();
    }
}
