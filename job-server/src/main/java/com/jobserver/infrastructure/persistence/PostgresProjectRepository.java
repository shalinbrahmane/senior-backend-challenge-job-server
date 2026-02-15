package com.jobserver.infrastructure.persistence;

import com.jobserver.application.ports.ProjectRepository;
import com.jobserver.domain.Project;
import io.vertx.core.Future;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.Row;
import io.vertx.sqlclient.Tuple;

import java.util.UUID;

public class PostgresProjectRepository implements ProjectRepository {

    private final Pool pool;

    public PostgresProjectRepository(Pool pool) {
        this.pool = pool;
    }

    @Override
    public Future<Project> findById(UUID projectId) {
        String sql = "SELECT * FROM projects WHERE id = $1";

        return pool.preparedQuery(sql)
            .execute(Tuple.of(projectId))
            .map(rows -> {
                if (rows.size() == 0) {
                    throw new IllegalArgumentException("Project not found: " + projectId);
                }
                Row row = rows.iterator().next();
                return mapRow(row);
            });
    }

    @Override
    public Future<Boolean> existsById(UUID projectId) {
        String sql = "SELECT COUNT(*) as cnt FROM projects WHERE id = $1";

        return pool.preparedQuery(sql)
            .execute(Tuple.of(projectId))
            .map(rows -> rows.iterator().next().getLong("cnt") > 0);
    }

    private Project mapRow(Row row) {
        return new Project(
            row.getUUID("id"),
            row.getString("name"),
            row.getString("description"),
            row.getLocalDateTime("created_at").toInstant(java.time.ZoneOffset.UTC)
        );
    }
}
