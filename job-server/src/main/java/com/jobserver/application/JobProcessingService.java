package com.jobserver.application;

import com.jobserver.application.ports.*;
import com.jobserver.domain.*;
import io.vertx.core.Future;
import io.vertx.core.Vertx;

import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Application service implementing job processing use cases.
 * Handles Stories 1-4: submission, retrieval, linked entities, async processing.
 */
public class JobProcessingService {

    private static final Logger LOGGER = Logger.getLogger(JobProcessingService.class.getName());

    private final JobRepository jobRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final ExternalServicePort externalService;
    private final Vertx vertx;

    public JobProcessingService(JobRepository jobRepository,
                                TaskRepository taskRepository,
                                UserRepository userRepository,
                                ProjectRepository projectRepository,
                                ExternalServicePort externalService,
                                Vertx vertx) {
        this.jobRepository = jobRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.externalService = externalService;
        this.vertx = vertx;
    }

    /**
     * Submit a new job for processing.
     * Returns immediately with PENDING status.
     */
    public Future<Job> submitJob(UUID userId, UUID projectId, Object parameters) {
        // Validate user exists
        return userRepository.existsById(userId)
            .compose(userExists -> {
                if (!userExists) {
                    return Future.failedFuture(new IllegalArgumentException("User not found: " + userId));
                }

                // Validate project exists if provided
                if (projectId != null) {
                    return projectRepository.existsById(projectId)
                        .compose(projectExists -> {
                            if (!projectExists) {
                                return Future.failedFuture(
                                    new IllegalArgumentException("Project not found: " + projectId));
                            }
                            return createAndProcessJob(userId, projectId, parameters);
                        });
                }

                return createAndProcessJob(userId, projectId, parameters);
            });
    }

    private Future<Job> createAndProcessJob(UUID userId, UUID projectId, Object parameters) {
        Job job = Job.createPending(userId, projectId, parameters);

        return jobRepository.save(job)
            .compose(savedJob -> {
                // Create a task for the external service call
                Task task = Task.create(savedJob.getId(), "EXTERNAL_PROCESS", parameters);
                return taskRepository.save(task)
                    .map(savedTask -> {
                        // Process asynchronously without blocking
                        LOGGER.info("Job " + savedJob.getId() + " submitted, starting async processing");
                        processJobAsync(savedJob.getId(), savedTask.getId());
                        return savedJob;
                    });
            });
    }

    /**
     * Get job with full details including tasks, user, and project info.
     */
    public Future<JobDetail> getJobDetail(UUID jobId) {
        return jobRepository.findById(jobId)
            .compose(job -> {
                // Fetch tasks, user, and project in parallel
                Future<List<Task>> tasksFuture = taskRepository.findByJobId(jobId);
                Future<User> userFuture = userRepository.findById(job.getUserId());
                Future<Project> projectFuture = job.getProjectId() != null
                    ? projectRepository.findById(job.getProjectId())
                    : Future.succeededFuture(null);

                return Future.all(tasksFuture, userFuture, projectFuture)
                    .map(composite -> new JobDetail(
                        job,
                        composite.resultAt(1),
                        composite.resultAt(2),
                        composite.resultAt(0)
                    ));
            });
    }

    /**
     * Process job asynchronously in background.
     */
    private void processJobAsync(UUID jobId, UUID taskId) {
        vertx.<Job>executeBlocking(promise -> {
            LOGGER.info("Processing job " + jobId + " task " + taskId);

            // Mark job and task as PROCESSING
            jobRepository.findById(jobId)
                .compose(job -> {
                    job.markAsProcessing();
                    return jobRepository.save(job);
                })
                .compose(job -> taskRepository.findById(taskId)
                    .compose(task -> {
                        task.markAsProcessing();
                        return taskRepository.save(task);
                    })
                    .compose(task ->
                        // Call external service
                        externalService.processJob(job.getId())
                            .compose(result -> {
                                LOGGER.info("Job " + jobId + " external call succeeded");
                                // Mark task as completed
                                task.markAsCompleted(result);
                                return taskRepository.save(task)
                                    .compose(savedTask -> {
                                        // Mark job as completed
                                        job.markAsCompleted(result);
                                        return jobRepository.save(job);
                                    });
                            })
                            .recover(error -> {
                                LOGGER.log(Level.WARNING,
                                    "Job " + jobId + " failed: " + error.getMessage(), error);
                                // Mark task as failed
                                task.markAsFailed(error.getMessage());
                                return taskRepository.save(task)
                                    .compose(savedTask -> {
                                        // Mark job as failed
                                        job.markAsFailed(error.getMessage());
                                        return jobRepository.save(job);
                                    });
                            })
                    )
                )
                .onComplete(promise);
        }, false); // ordered=false allows parallel execution across multiple jobs
    }
}
