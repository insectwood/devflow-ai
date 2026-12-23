package com.insectwood.devflow.project;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ApprovalRouteStepRepository extends JpaRepository<ApprovalRouteStep, ApprovalRouteStep.Key> {

    @Query("select s from ApprovalRouteStep s where s.id.routeId = :routeId order by s.id.stepNo")
    List<ApprovalRouteStep> findByRoute(UUID routeId);

    /** Clears the persistence context so that new steps with the same keys are inserted. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ApprovalRouteStep s where s.id.routeId = :routeId")
    void deleteByRoute(UUID routeId);
}
