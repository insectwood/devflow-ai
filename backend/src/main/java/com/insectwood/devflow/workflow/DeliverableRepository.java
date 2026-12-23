package com.insectwood.devflow.workflow;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface DeliverableRepository extends JpaRepository<Deliverable, UUID> {

    List<Deliverable> findByProjectId(UUID projectId);
}
