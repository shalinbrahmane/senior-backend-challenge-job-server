package com.jobserver.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Job domain entity
 */
class JobTest {

    @Test
    void testCreatePendingJob() {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        Object parameters = new java.util.HashMap<String, String>();

        // Act
        Job job = Job.createPending(userId, projectId, parameters);

        // Assert
        assertNotNull(job.getId(), "Job ID should be generated");
        assertEquals(JobStatus.PENDING, job.getStatus(), "Initial status should be PENDING");
        assertEquals(userId, job.getUserId(), "User ID should match");
        assertEquals(projectId, job.getProjectId(), "Project ID should match");
        assertEquals(parameters, job.getParameters(), "Parameters should match");
        assertNull(job.getResult(), "Result should be null initially");
        assertNull(job.getErrorMessage(), "Error message should be null initially");
        assertNotNull(job.getCreatedAt(), "Created timestamp should be set");
        assertNotNull(job.getUpdatedAt(), "Updated timestamp should be set");
    }

    @Test
    void testMarkAsProcessing() {
        // Arrange
        Job job = Job.createPending(UUID.randomUUID(), UUID.randomUUID(), null);

        // Act
        job.markAsProcessing();

        // Assert
        assertEquals(JobStatus.PROCESSING, job.getStatus(), "Status should be PROCESSING");
    }

    @Test
    void testMarkAsCompleted() {
        // Arrange
        Job job = Job.createPending(UUID.randomUUID(), UUID.randomUUID(), null);
        Object result = new java.util.HashMap<String, String>();

        // Act
        job.markAsCompleted(result);

        // Assert
        assertEquals(JobStatus.COMPLETED, job.getStatus(), "Status should be COMPLETED");
        assertEquals(result, job.getResult(), "Result should be set");
        assertNull(job.getErrorMessage(), "Error message should remain null");
    }

    @Test
    void testMarkAsFailed() {
        // Arrange
        Job job = Job.createPending(UUID.randomUUID(), UUID.randomUUID(), null);
        String errorMessage = "External service timeout";

        // Act
        job.markAsFailed(errorMessage);

        // Assert
        assertEquals(JobStatus.FAILED, job.getStatus(), "Status should be FAILED");
        assertEquals(errorMessage, job.getErrorMessage(), "Error message should be set");
    }
}
