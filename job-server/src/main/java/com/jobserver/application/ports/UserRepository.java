package com.jobserver.application.ports;

import com.jobserver.domain.User;
import io.vertx.core.Future;

import java.util.UUID;

/**
 * Output port for user persistence.
 */
public interface UserRepository {

    Future<User> findById(UUID userId);

    Future<Boolean> existsById(UUID userId);
}
