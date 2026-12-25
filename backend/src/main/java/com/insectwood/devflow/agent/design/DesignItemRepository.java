package com.insectwood.devflow.agent.design;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Insert and read only. */
interface DesignItemRepository extends Repository<DesignItem, UUID> {

    DesignItem save(DesignItem item);

    List<DesignItem> findByDesignDocumentId(UUID designDocumentId);
}
