package com.jobserver.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain entity representing a user in the system.
 */
public class User {
    private final UUID id;
    private final String name;
    private final String email;
    private final Instant createdAt;

    public User(UUID id, String name, String email, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public Instant getCreatedAt() { return createdAt; }
}
