package com.jobserver.application.ports;

import com.jobserver.domain.Project;
import io.vertx.core.Future;

import java.util.UUID;

/**
 * Output port for project persistence.
 */
public interface ProjectRepository {

    Future<Project> findById(UUID projectId);

    Future<Boolean> existsById(UUID projectId);
}
