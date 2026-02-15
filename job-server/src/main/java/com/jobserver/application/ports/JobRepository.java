package com.jobserver.application.ports;

import com.jobserver.domain.Job;
import io.vertx.core.Future;

import java.util.UUID;

/**
 * Output port for job persistence.
 * This interface defines what the application layer needs from the infrastructure layer.
 */
public interface JobRepository {

    /**
     * Save a new job or update an existing one
     */
    Future<Job> save(Job job);

    /**
     * Find a job by its ID
     */
    Future<Job> findById(UUID jobId);

    /**
     * Find all jobs for a user
     */
    Future<java.util.List<Job>> findByUserId(UUID userId);
}
