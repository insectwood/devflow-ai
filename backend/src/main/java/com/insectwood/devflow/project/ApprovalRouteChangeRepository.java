package com.insectwood.devflow.project;

import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Insert only: the history has no screen or API in this version. */
interface ApprovalRouteChangeRepository extends Repository<ApprovalRouteChange, UUID> {

    ApprovalRouteChange save(ApprovalRouteChange change);
}
