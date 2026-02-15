package com.jobserver.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain entity representing a project in the system.
 */
public class Project {
    private final UUID id;
    private final String name;
    private final String description;
    private final Instant createdAt;

    public Project(UUID id, String name, String description, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }
}
