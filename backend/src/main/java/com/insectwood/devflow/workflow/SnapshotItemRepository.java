package com.insectwood.devflow.workflow;

import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Insert only: the snapshots have no screen or API in this version. */
interface SnapshotItemRepository extends Repository<SnapshotItem, UUID> {

    SnapshotItem save(SnapshotItem item);
}
