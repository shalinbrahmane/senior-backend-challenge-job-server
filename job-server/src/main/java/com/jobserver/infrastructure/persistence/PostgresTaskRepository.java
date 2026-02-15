package com.jobserver.infrastructure.persistence;

import com.jobserver.application.ports.TaskRepository;
import com.jobserver.domain.Task;
import com.jobserver.domain.TaskStatus;
import io.vertx.core.Future;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.Row;
import io.vertx.sqlclient.Tuple;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

public class PostgresTaskRepository implements TaskRepository {

    private final Pool pool;

    public PostgresTaskRepository(Pool pool) {
        this.pool = pool;
    }

    @Override
    public Future<Task> save(Task task) {
        String sql = """
            INSERT INTO tasks (id, job_id, status, type, metadata, result, error_message, created_at, updated_at)
            VALUES ($1, $2, $3, $4, $5::jsonb, $6::jsonb, $7, $8, $9)
            ON CONFLICT (id) DO UPDATE SET
                status = EXCLUDED.status,
                result = EXCLUDED.result,
                error_message = EXCLUDED.error_message,
                updated_at = EXCLUDED.updated_at
            RETURNING *
        """;

        try {
            Tuple params = Tuple.of(
                task.getId(),
                task.getJobId(),
                task.getStatus().name(),
                task.getType(),
                JsonMapper.toJson(task.getMetadata()),
                JsonMapper.toJson(task.getResult()),
                task.getErrorMessage(),
                LocalDateTime.ofInstant(task.getCreatedAt(), ZoneOffset.UTC),
                LocalDateTime.ofInstant(task.getUpdatedAt(), ZoneOffset.UTC)
            );

            return pool.preparedQuery(sql)
                .execute(params)
                .map(rows -> mapRow(rows.iterator().next()));
        } catch (Exception e) {
            return Future.failedFuture(e);
        }
    }

    @Override
    public Future<List<Task>> findByJobId(UUID jobId) {
        String sql = "SELECT * FROM tasks WHERE job_id = $1 ORDER BY created_at";

        return pool.preparedQuery(sql)
            .execute(Tuple.of(jobId))
            .map(rows -> {
                List<Task> tasks = new ArrayList<>();
                for (Row row : rows) {
                    tasks.add(mapRow(row));
                }
                return tasks;
            });
    }

    @Override
    public Future<Task> findById(UUID taskId) {
        String sql = "SELECT * FROM tasks WHERE id = $1";

        return pool.preparedQuery(sql)
            .execute(Tuple.of(taskId))
            .map(rows -> {
                if (rows.size() == 0) {
                    throw new IllegalArgumentException("Task not found: " + taskId);
                }
                return mapRow(rows.iterator().next());
            });
    }

    private Task mapRow(Row row) {
        return new Task(
            row.getUUID("id"),
            row.getUUID("job_id"),
            TaskStatus.valueOf(row.getString("status")),
            row.getString("type"),
            JsonMapper.fromJson(row.getString("metadata")),
            JsonMapper.fromJson(row.getString("result")),
            row.getString("error_message"),
            row.getLocalDateTime("created_at").toInstant(java.time.ZoneOffset.UTC),
            row.getLocalDateTime("updated_at").toInstant(java.time.ZoneOffset.UTC)
        );
    }
}
