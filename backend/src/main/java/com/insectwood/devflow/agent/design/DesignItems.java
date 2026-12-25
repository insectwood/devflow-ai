package com.insectwood.devflow.agent.design;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/** The items of a saved document, in SCR, API, DB, FLW order and by number within a type. */
@Component
class DesignItems {

    record Item(String code, ItemType type, String title, String body, List<UUID> requirementIds) {
    }

    private final DesignItemRepository items;
    private final DesignItemRequirementRepository links;

    DesignItems(DesignItemRepository items, DesignItemRequirementRepository links) {
        this.items = items;
        this.links = links;
    }

    List<Item> of(UUID designDocumentId) {
        List<DesignItem> found = items.findByDesignDocumentId(designDocumentId);
        Map<UUID, List<UUID>> byItem = links.findByIdDesignItemIdIn(found.stream().map(DesignItem::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(link -> link.getId().designItemId(),
                        Collectors.mapping(link -> link.getId().requirementId(), Collectors.toList())));
        return found.stream()
                // The number has at least three digits, so a longer code is a later one
                .sorted(Comparator.comparing(DesignItem::getType)
                        .thenComparingInt(item -> item.getCode().length())
                        .thenComparing(DesignItem::getCode))
                .map(item -> new Item(item.getCode(), item.getType(), item.getTitle(), item.getBody(),
                        byItem.getOrDefault(item.getId(), List.of())))
                .toList();
    }
}
