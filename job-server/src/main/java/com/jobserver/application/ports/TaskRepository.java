package com.jobserver.application.ports;

import com.jobserver.domain.Task;
import io.vertx.core.Future;

import java.util.List;
import java.util.UUID;

/**
 * Output port for task persistence.
 */
public interface TaskRepository {

    Future<Task> save(Task task);

    Future<List<Task>> findByJobId(UUID jobId);

    Future<Task> findById(UUID taskId);
}
