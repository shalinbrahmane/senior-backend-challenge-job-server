package com.jobserver.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain entity representing a task within a job.
 * Each job can contain multiple tasks, each with their own status and metadata.
 */
public class Task {
    private final UUID id;
    private final UUID jobId;
    private TaskStatus status;
    private final String type;
    private Object metadata;
    private Object result;
    private String errorMessage;
    private final Instant createdAt;
    private Instant updatedAt;

    public Task(UUID id, UUID jobId, TaskStatus status, String type, Object metadata,
                Object result, String errorMessage, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.jobId = jobId;
        this.status = status;
        this.type = type;
        this.metadata = metadata;
        this.result = result;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Task create(UUID jobId, String type, Object metadata) {
        Instant now = Instant.now();
        return new Task(
            UUID.randomUUID(),
            jobId,
            TaskStatus.PENDING,
            type,
            metadata,
            null,
            null,
            now,
            now
        );
    }

    public void markAsProcessing() {
        this.status = TaskStatus.PROCESSING;
        this.updatedAt = Instant.now();
    }

    public void markAsCompleted(Object result) {
        this.status = TaskStatus.COMPLETED;
        this.result = result;
        this.updatedAt = Instant.now();
    }

    public void markAsFailed(String errorMessage) {
        this.status = TaskStatus.FAILED;
        this.errorMessage = errorMessage;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getJobId() { return jobId; }
    public TaskStatus getStatus() { return status; }
    public String getType() { return type; }
    public Object getMetadata() { return metadata; }
    public Object getResult() { return result; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
