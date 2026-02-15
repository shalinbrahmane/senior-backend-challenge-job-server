package com.jobserver.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain entity representing an asynchronous job.
 */
public class Job {
    private final UUID id;
    private JobStatus status;
    private final UUID userId;
    private final UUID projectId;
    private Object parameters;
    private Object result;
    private String errorMessage;
    private final Instant createdAt;
    private Instant updatedAt;

    public Job(UUID id, JobStatus status, UUID userId, UUID projectId, Object parameters,
               Object result, String errorMessage, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.status = status;
        this.userId = userId;
        this.projectId = projectId;
        this.parameters = parameters;
        this.result = result;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * Factory method to create a new pending job
     */
    public static Job createPending(UUID userId, UUID projectId, Object parameters) {
        Instant now = Instant.now();
        return new Job(
            UUID.randomUUID(),
            JobStatus.PENDING,
            userId,
            projectId,
            parameters,
            null,
            null,
            now,
            now
        );
    }

    /**
     * Mark job as processing
     */
    public void markAsProcessing() {
        this.status = JobStatus.PROCESSING;
        this.updatedAt = Instant.now();
    }

    /**
     * Mark job as completed with result
     */
    public void markAsCompleted(Object result) {
        this.status = JobStatus.COMPLETED;
        this.result = result;
        this.updatedAt = Instant.now();
    }

    /**
     * Mark job as failed with error message
     */
    public void markAsFailed(String errorMessage) {
        this.status = JobStatus.FAILED;
        this.errorMessage = errorMessage;
        this.updatedAt = Instant.now();
    }

    // Getters
    public UUID getId() {
        return id;
    }

    public JobStatus getStatus() {
        return status;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public Object getParameters() {
        return parameters;
    }

    public Object getResult() {
        return result;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
