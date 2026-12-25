package com.insectwood.devflow.workflow;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Insert and read only. */
interface SnapshotItemRepository extends Repository<SnapshotItem, UUID> {

    SnapshotItem save(SnapshotItem item);

    List<SnapshotItem> findByDeliverableIdAndRoundNo(UUID deliverableId, int roundNo);
}
