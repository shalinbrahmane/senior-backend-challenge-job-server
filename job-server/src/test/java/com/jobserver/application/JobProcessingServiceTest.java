package com.jobserver.application;

import com.jobserver.application.ports.*;
import com.jobserver.domain.*;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.junit5.VertxExtension;
import io.vertx.junit5.VertxTestContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for JobProcessingService covering all user stories
 */
@ExtendWith({VertxExtension.class, MockitoExtension.class})
class JobProcessingServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ExternalServicePort externalService;

    private JobProcessingService jobService;
    private Vertx vertx;

    @BeforeEach
    void setUp(Vertx vertx) {
        this.vertx = vertx;
        this.jobService = new JobProcessingService(
            jobRepository, taskRepository, userRepository,
            projectRepository, externalService, vertx
        );
    }

    // ---- Submit Job ----
    @Test
    void testSubmitJob_HappyPath(VertxTestContext testContext) {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        Object parameters = java.util.Map.of("key", "value");

        Job expectedJob = Job.createPending(userId, projectId, parameters);
        Task expectedTask = Task.create(expectedJob.getId(), "EXTERNAL_PROCESS", parameters);

        when(userRepository.existsById(userId)).thenReturn(Future.succeededFuture(true));
        when(projectRepository.existsById(projectId)).thenReturn(Future.succeededFuture(true));
        when(jobRepository.save(any(Job.class))).thenReturn(Future.succeededFuture(expectedJob));
        when(taskRepository.save(any(Task.class))).thenReturn(Future.succeededFuture(expectedTask));

        // Act
        jobService.submitJob(userId, projectId, parameters)
            .onComplete(testContext.succeeding(job -> testContext.verify(() -> {
                // Assert
                assertNotNull(job, "Job should not be null");
                assertEquals(JobStatus.PENDING, job.getStatus(), "Job status should be PENDING");
                assertEquals(userId, job.getUserId(), "User ID should match");
                assertEquals(projectId, job.getProjectId(), "Project ID should match");

                // Verify repository was called
                verify(jobRepository).save(any(Job.class));
                verify(taskRepository).save(any(Task.class));

                testContext.completeNow();
            })));
    }

    @Test
    void testSubmitJob_ReturnsImmediately(VertxTestContext testContext) {
        // Arrange
        UUID userId = UUID.randomUUID();

        Job job = Job.createPending(userId, null, null);
        Task task = Task.create(job.getId(), "EXTERNAL_PROCESS", null);

        when(userRepository.existsById(userId)).thenReturn(Future.succeededFuture(true));
        when(jobRepository.save(any(Job.class))).thenReturn(Future.succeededFuture(job));
        when(taskRepository.save(any(Task.class))).thenReturn(Future.succeededFuture(task));

        long startTime = System.currentTimeMillis();

        // Act
        jobService.submitJob(userId, null, null)
            .onComplete(testContext.succeeding(result -> testContext.verify(() -> {
                long duration = System.currentTimeMillis() - startTime;

                // Assert - submission should return quickly without waiting for external service
                assertTrue(duration < 500, "Job submission should return immediately");
                assertEquals(JobStatus.PENDING, result.getStatus());

                testContext.completeNow();
            })));
    }

    @Test
    void testSubmitJob_WithoutProject(VertxTestContext testContext) {
        // Arrange
        UUID userId = UUID.randomUUID();

        Job job = Job.createPending(userId, null, null);
        Task task = Task.create(job.getId(), "EXTERNAL_PROCESS", null);

        when(userRepository.existsById(userId)).thenReturn(Future.succeededFuture(true));
        when(jobRepository.save(any(Job.class))).thenReturn(Future.succeededFuture(job));
        when(taskRepository.save(any(Task.class))).thenReturn(Future.succeededFuture(task));

        // Act
        jobService.submitJob(userId, null, null)
            .onComplete(testContext.succeeding(result -> testContext.verify(() -> {
                assertNull(result.getProjectId(), "Project ID should be null");
                // Should NOT call projectRepository.existsById when projectId is null
                verify(projectRepository, never()).existsById(any());
                testContext.completeNow();
            })));
    }

    // ---- Retrieve Job Status / Result ----
    @Test
    void testGetJobDetail_WithTasks(VertxTestContext testContext) {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();

        Job job = new Job(jobId, JobStatus.COMPLETED, userId, projectId,
            null, java.util.Map.of("value", 42), null,
            Instant.now(), Instant.now());

        User user = new User(userId, "John Doe", "john@example.com", Instant.now());
        Project project = new Project(projectId, "Project Alpha", "desc", Instant.now());
        Task task = Task.create(jobId, "EXTERNAL_PROCESS", null);
        task.markAsCompleted(java.util.Map.of("value", 42));

        when(jobRepository.findById(jobId)).thenReturn(Future.succeededFuture(job));
        when(taskRepository.findByJobId(jobId)).thenReturn(Future.succeededFuture(List.of(task)));
        when(userRepository.findById(userId)).thenReturn(Future.succeededFuture(user));
        when(projectRepository.findById(projectId)).thenReturn(Future.succeededFuture(project));

        // Act
        jobService.getJobDetail(jobId)
            .onComplete(testContext.succeeding(detail -> testContext.verify(() -> {
                // Assert
                assertNotNull(detail);
                assertEquals(jobId, detail.getJob().getId());
                assertEquals(JobStatus.COMPLETED, detail.getJob().getStatus());

                // ---- Retrieve Job Status / Result ----
                assertNotNull(detail.getTasks());
                assertEquals(1, detail.getTasks().size());
                assertEquals(TaskStatus.COMPLETED, detail.getTasks().get(0).getStatus());

                // ---- Linked Entities Validation ----
                assertNotNull(detail.getUser());
                assertEquals("John Doe", detail.getUser().getName());
                assertNotNull(detail.getProject());
                assertEquals("Project Alpha", detail.getProject().getName());

                testContext.completeNow();
            })));
    }

    @Test
    void testGetJobDetail_NotFound(VertxTestContext testContext) {
        // Arrange
        UUID jobId = UUID.randomUUID();

        when(jobRepository.findById(jobId))
            .thenReturn(Future.failedFuture(new IllegalArgumentException("Job not found")));

        // Act
        jobService.getJobDetail(jobId)
            .onComplete(testContext.failing(error -> testContext.verify(() -> {
                assertTrue(error.getMessage().contains("Job not found"));
                verify(jobRepository).findById(jobId);
                testContext.completeNow();
            })));
    }

    @Test
    void testGetJobDetail_WithoutProject(VertxTestContext testContext) {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();

        Job job = new Job(jobId, JobStatus.PENDING, userId, null,
            null, null, null, Instant.now(), Instant.now());

        User user = new User(userId, "Jane Smith", "jane@example.com", Instant.now());

        when(jobRepository.findById(jobId)).thenReturn(Future.succeededFuture(job));
        when(taskRepository.findByJobId(jobId)).thenReturn(Future.succeededFuture(List.of()));
        when(userRepository.findById(userId)).thenReturn(Future.succeededFuture(user));

        // Act
        jobService.getJobDetail(jobId)
            .onComplete(testContext.succeeding(detail -> testContext.verify(() -> {
                assertNull(detail.getProject(), "Project should be null when not set");
                assertNotNull(detail.getUser());
                verify(projectRepository, never()).findById(any());
                testContext.completeNow();
            })));
    }

    // ---- Linked Entities Validation ----
    @Test
    void testSubmitJob_InvalidUser(VertxTestContext testContext) {
        // Arrange
        UUID invalidUserId = UUID.randomUUID();

        when(userRepository.existsById(invalidUserId)).thenReturn(Future.succeededFuture(false));

        // Act
        jobService.submitJob(invalidUserId, null, null)
            .onComplete(testContext.failing(error -> testContext.verify(() -> {
                assertTrue(error.getMessage().contains("User not found"));
                // Should never try to save a job for an invalid user
                verify(jobRepository, never()).save(any());
                testContext.completeNow();
            })));
    }

    @Test
    void testSubmitJob_InvalidProject(VertxTestContext testContext) {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID invalidProjectId = UUID.randomUUID();

        when(userRepository.existsById(userId)).thenReturn(Future.succeededFuture(true));
        when(projectRepository.existsById(invalidProjectId)).thenReturn(Future.succeededFuture(false));

        // Act
        jobService.submitJob(userId, invalidProjectId, null)
            .onComplete(testContext.failing(error -> testContext.verify(() -> {
                assertTrue(error.getMessage().contains("Project not found"));
                verify(jobRepository, never()).save(any());
                testContext.completeNow();
            })));
    }
}
