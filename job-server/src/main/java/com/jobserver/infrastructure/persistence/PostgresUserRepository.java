package com.jobserver.infrastructure.persistence;

import com.jobserver.application.ports.UserRepository;
import com.jobserver.domain.User;
import io.vertx.core.Future;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.Row;
import io.vertx.sqlclient.Tuple;

import java.util.UUID;

public class PostgresUserRepository implements UserRepository {

    private final Pool pool;

    public PostgresUserRepository(Pool pool) {
        this.pool = pool;
    }

    @Override
    public Future<User> findById(UUID userId) {
        String sql = "SELECT * FROM users WHERE id = $1";

        return pool.preparedQuery(sql)
            .execute(Tuple.of(userId))
            .map(rows -> {
                if (rows.size() == 0) {
                    throw new IllegalArgumentException("User not found: " + userId);
                }
                Row row = rows.iterator().next();
                return mapRow(row);
            });
    }

    @Override
    public Future<Boolean> existsById(UUID userId) {
        String sql = "SELECT COUNT(*) as cnt FROM users WHERE id = $1";

        return pool.preparedQuery(sql)
            .execute(Tuple.of(userId))
            .map(rows -> rows.iterator().next().getLong("cnt") > 0);
    }

    private User mapRow(Row row) {
        return new User(
            row.getUUID("id"),
            row.getString("name"),
            row.getString("email"),
            row.getLocalDateTime("created_at").toInstant(java.time.ZoneOffset.UTC)
        );
    }
}
