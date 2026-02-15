package com.jobserver.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Task domain entity
 */
class TaskTest {

    @Test
    void testCreateTask() {
        UUID jobId = UUID.randomUUID();
        Object metadata = java.util.Map.of("key", "value");

        Task task = Task.create(jobId, "EXTERNAL_PROCESS", metadata);

        assertNotNull(task.getId());
        assertEquals(jobId, task.getJobId());
        assertEquals(TaskStatus.PENDING, task.getStatus());
        assertEquals("EXTERNAL_PROCESS", task.getType());
        assertEquals(metadata, task.getMetadata());
        assertNull(task.getResult());
        assertNull(task.getErrorMessage());
        assertNotNull(task.getCreatedAt());
        assertNotNull(task.getUpdatedAt());
    }

    @Test
    void testMarkAsProcessing() {
        Task task = Task.create(UUID.randomUUID(), "EXTERNAL_PROCESS", null);

        task.markAsProcessing();

        assertEquals(TaskStatus.PROCESSING, task.getStatus());
    }

    @Test
    void testMarkAsCompleted() {
        Task task = Task.create(UUID.randomUUID(), "EXTERNAL_PROCESS", null);
        Object result = java.util.Map.of("value", 42);

        task.markAsCompleted(result);

        assertEquals(TaskStatus.COMPLETED, task.getStatus());
        assertEquals(result, task.getResult());
        assertNull(task.getErrorMessage());
    }

    @Test
    void testMarkAsFailed() {
        Task task = Task.create(UUID.randomUUID(), "EXTERNAL_PROCESS", null);

        task.markAsFailed("Timeout");

        assertEquals(TaskStatus.FAILED, task.getStatus());
        assertEquals("Timeout", task.getErrorMessage());
    }

    @Test
    void testTaskLifecycle() {
        Task task = Task.create(UUID.randomUUID(), "EXTERNAL_PROCESS", null);

        assertEquals(TaskStatus.PENDING, task.getStatus());

        task.markAsProcessing();
        assertEquals(TaskStatus.PROCESSING, task.getStatus());

        task.markAsCompleted(java.util.Map.of("done", true));
        assertEquals(TaskStatus.COMPLETED, task.getStatus());
        assertNotNull(task.getResult());
    }
}
