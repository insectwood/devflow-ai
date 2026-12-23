package com.insectwood.devflow.project;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface ApprovalRouteRepository extends JpaRepository<ApprovalRoute, UUID> {

    Optional<ApprovalRoute> findByProjectIdAndDeliverableType(UUID projectId, DeliverableType deliverableType);
}
