package com.jobserver.infrastructure.persistence;

import com.jobserver.application.ports.JobRepository;
import com.jobserver.domain.Job;
import com.jobserver.domain.JobStatus;
import io.vertx.core.Future;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.Row;
import io.vertx.sqlclient.Tuple;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * PostgreSQL implementation of JobRepository.
 * This is an infrastructure adapter implementing the output port.
 */
public class PostgresJobRepository implements JobRepository {

    private final Pool pool;

    public PostgresJobRepository(Pool pool) {
        this.pool = pool;
    }

    @Override
    public Future<Job> save(Job job) {
        String sql = """
            INSERT INTO jobs (id, status, user_id, project_id, parameters, result, error_message, created_at, updated_at)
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
                job.getId(),
                job.getStatus().name(),
                job.getUserId(),
                job.getProjectId(),
                JsonMapper.toJson(job.getParameters()),
                JsonMapper.toJson(job.getResult()),
                job.getErrorMessage(),
                LocalDateTime.ofInstant(job.getCreatedAt(), ZoneOffset.UTC),
                LocalDateTime.ofInstant(job.getUpdatedAt(), ZoneOffset.UTC)
            );

            return pool.preparedQuery(sql)
                .execute(params)
                .map(rows -> {
                    Row row = rows.iterator().next();
                    return mapRow(row);
                });
        } catch (Exception e) {
            return Future.failedFuture(e);
        }
    }

    @Override
    public Future<Job> findById(UUID jobId) {
        String sql = "SELECT * FROM jobs WHERE id = $1";

        return pool.preparedQuery(sql)
            .execute(Tuple.of(jobId))
            .map(rows -> {
                if (rows.size() == 0) {
                    throw new IllegalArgumentException("Job not found: " + jobId);
                }
                return mapRow(rows.iterator().next());
            });
    }

    @Override
    public Future<List<Job>> findByUserId(UUID userId) {
        String sql = "SELECT * FROM jobs WHERE user_id = $1 ORDER BY created_at DESC";

        return pool.preparedQuery(sql)
            .execute(Tuple.of(userId))
            .map(rows -> {
                List<Job> jobs = new ArrayList<>();
                for (Row row : rows) {
                    jobs.add(mapRow(row));
                }
                return jobs;
            });
    }

    private Job mapRow(Row row) {
        return new Job(
            row.getUUID("id"),
            JobStatus.valueOf(row.getString("status")),
            row.getUUID("user_id"),
            row.getUUID("project_id"),
            JsonMapper.fromJson(row.getString("parameters")),
            JsonMapper.fromJson(row.getString("result")),
            row.getString("error_message"),
            row.getLocalDateTime("created_at").toInstant(java.time.ZoneOffset.UTC),
            row.getLocalDateTime("updated_at").toInstant(java.time.ZoneOffset.UTC)
        );
    }
}
