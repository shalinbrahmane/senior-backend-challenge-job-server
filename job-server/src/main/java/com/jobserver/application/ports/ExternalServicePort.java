package com.jobserver.application.ports;

import io.vertx.core.Future;

import java.util.UUID;

/**
 * Output port for external service integration.
 * Defines the contract for calling the external processing service.
 */
public interface ExternalServicePort {

    /**
     * Process a job by calling the external service
     * @param jobId The job ID to process
     * @return Future with the processing result
     */
    Future<Object> processJob(UUID jobId);
}
