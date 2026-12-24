package com.finora.category;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "name", length = 80, nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 16, nullable = false)
    private CategoryType type;

    @Column(name = "icon", length = 64, nullable = false)
    private String icon = "tag";

    @Column(name = "color", length = 16, nullable = false)
    private String color = "#64748B";

    @Column(name = "is_default", nullable = false)
    private boolean defaultCategory = false;

    @Column(name = "is_archived", nullable = false)
    private boolean archived = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public static Category defaultOf(UUID userId, String name, CategoryType type, String icon, String color) {
        Category c = new Category();
        c.userId = userId;
        c.name = name;
        c.type = type;
        c.icon = icon;
        c.color = color;
        c.defaultCategory = true;
        return c;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getName() { return name; }
    public CategoryType getType() { return type; }
    public String getIcon() { return icon; }
    public String getColor() { return color; }
    public boolean isDefaultCategory() { return defaultCategory; }
    public boolean isArchived() { return archived; }
}
