package com.insectwood.devflow.agent.design;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** DES-DB-017. */
@Entity
@Immutable
@Table(name = "design_items")
class DesignItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "design_document_id", nullable = false)
    private UUID designDocumentId;

    @Column(nullable = false, length = 20)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false)
    private ItemType type;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 800)
    private String body;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DesignItem() {
    }

    DesignItem(UUID designDocumentId, String code, ItemType type, String title, String body, Instant now) {
        this.designDocumentId = designDocumentId;
        this.code = code;
        this.type = type;
        this.title = title;
        this.body = body;
        this.createdAt = now.truncatedTo(ChronoUnit.MICROS);
    }

    UUID getId() {
        return id;
    }

    String getCode() {
        return code;
    }

    ItemType getType() {
        return type;
    }

    String getTitle() {
        return title;
    }

    String getBody() {
        return body;
    }
}
