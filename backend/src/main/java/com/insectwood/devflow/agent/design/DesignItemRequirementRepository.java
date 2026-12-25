package com.insectwood.devflow.agent.design;

import java.util.Collection;
import java.util.List;

import org.springframework.data.repository.Repository;

/** Insert and read only. */
interface DesignItemRequirementRepository extends Repository<DesignItemRequirement, DesignItemRequirement.Key> {

    DesignItemRequirement save(DesignItemRequirement link);

    List<DesignItemRequirement> findByIdDesignItemIdIn(Collection<java.util.UUID> designItemIds);
}
