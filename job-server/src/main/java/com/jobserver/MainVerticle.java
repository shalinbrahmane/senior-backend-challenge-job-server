package com.jobserver;

import com.jobserver.application.JobProcessingService;
import com.jobserver.infrastructure.external.ExternalServiceClient;
import com.jobserver.infrastructure.http.JobHttpController;
import com.jobserver.infrastructure.persistence.PostgresJobRepository;
import com.jobserver.infrastructure.persistence.PostgresTaskRepository;
import com.jobserver.infrastructure.persistence.PostgresUserRepository;
import com.jobserver.infrastructure.persistence.PostgresProjectRepository;
import io.vertx.core.AbstractVerticle;
import io.vertx.core.Promise;
import io.vertx.core.http.HttpServer;
import io.vertx.ext.web.Router;
import io.vertx.pgclient.PgConnectOptions;
import io.vertx.pgclient.PgPool;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.PoolOptions;

/**
 * Main Verticle - Application entry point.
 * Wires up dependencies and starts the HTTP server.
 */
public class MainVerticle extends AbstractVerticle {

    @Override
    public void start(Promise<Void> startPromise) {
        // Database configuration from environment variables or config
        PgConnectOptions connectOptions = new PgConnectOptions()
            .setHost(getConfigValue("db.host", "DB_HOST", "localhost"))
            .setPort(Integer.parseInt(getConfigValue("db.port", "DB_PORT", "5432")))
            .setDatabase(getConfigValue("db.database", "DB_DATABASE", "jobs"))
            .setUser(getConfigValue("db.user", "DB_USER", "postgres"))
            .setPassword(getConfigValue("db.password", "DB_PASSWORD", "postgres"));

        PoolOptions poolOptions = new PoolOptions()
            .setMaxSize(20);

        Pool pool = PgPool.pool(vertx, connectOptions, poolOptions);

        // Initialize database schema
        initializeDatabase(pool)
            .compose(v -> {
                // Dependency injection - manual wiring (following DIP)
                PostgresJobRepository jobRepository = new PostgresJobRepository(pool);
                PostgresTaskRepository taskRepository = new PostgresTaskRepository(pool);
                PostgresUserRepository userRepository = new PostgresUserRepository(pool);
                PostgresProjectRepository projectRepository = new PostgresProjectRepository(pool);
                ExternalServiceClient externalService = new ExternalServiceClient(
                    vertx,
                    getConfigValue("external.host", "EXTERNAL_HOST", "mock-external"),
                    Integer.parseInt(getConfigValue("external.port", "EXTERNAL_PORT", "8081"))
                );
                JobProcessingService jobService = new JobProcessingService(
                    jobRepository,
                    taskRepository,
                    userRepository,
                    projectRepository,
                    externalService,
                    vertx
                );

                // HTTP server setup
                Router router = Router.router(vertx);
                JobHttpController controller = new JobHttpController(jobService);
                controller.createRouter(router);

                // Health check endpoint
                router.get("/health").handler(ctx ->
                    ctx.response()
                        .setStatusCode(200)
                        .end("OK")
                );

                int port = Integer.parseInt(getConfigValue("http.port", "HTTP_PORT", "8080"));
                HttpServer server = vertx.createHttpServer();

                return server
                    .requestHandler(router)
                    .listen(port)
                    .onSuccess(s ->
                        System.out.println("Job Server started on port " + port)
                    );
            })
            .onSuccess(v -> startPromise.complete())
            .onFailure(startPromise::fail);
    }

    private io.vertx.core.Future<Void> initializeDatabase(Pool pool) {
        String createTablesSQL = """
            -- Create users table if not exists
            CREATE TABLE IF NOT EXISTS users (
                id UUID PRIMARY KEY,
                name VARCHAR(255) NOT NULL,
                email VARCHAR(255) UNIQUE NOT NULL,
                created_at TIMESTAMP NOT NULL DEFAULT NOW()
            );

            -- Create projects table if not exists
            CREATE TABLE IF NOT EXISTS projects (
                id UUID PRIMARY KEY,
                name VARCHAR(255) NOT NULL,
                description TEXT,
                created_at TIMESTAMP NOT NULL DEFAULT NOW()
            );

            -- Create jobs table if not exists
            CREATE TABLE IF NOT EXISTS jobs (
                id UUID PRIMARY KEY,
                status VARCHAR(50) NOT NULL,
                user_id UUID NOT NULL REFERENCES users(id),
                project_id UUID REFERENCES projects(id),
                parameters JSONB,
                result JSONB,
                error_message TEXT,
                created_at TIMESTAMP NOT NULL,
                updated_at TIMESTAMP NOT NULL
            );

            CREATE INDEX IF NOT EXISTS idx_jobs_user_id ON jobs(user_id);
            CREATE INDEX IF NOT EXISTS idx_jobs_status ON jobs(status);

            -- Create tasks table if not exists (Story 2)
            CREATE TABLE IF NOT EXISTS tasks (
                id UUID PRIMARY KEY,
                job_id UUID NOT NULL REFERENCES jobs(id),
                status VARCHAR(50) NOT NULL,
                type VARCHAR(100) NOT NULL,
                metadata JSONB,
                result JSONB,
                error_message TEXT,
                created_at TIMESTAMP NOT NULL,
                updated_at TIMESTAMP NOT NULL
            );

            CREATE INDEX IF NOT EXISTS idx_tasks_job_id ON tasks(job_id);
        """;

        return pool.query(createTablesSQL)
            .execute()
            .compose(v -> insertSampleData(pool))
            .mapEmpty();
    }

    private io.vertx.core.Future<Void> insertSampleData(Pool pool) {
        String insertSampleSQL = """
            -- Insert sample users if not exists
            INSERT INTO users (id, name, email) VALUES
                ('550e8400-e29b-41d4-a716-446655440001', 'John Doe', 'john@example.com'),
                ('550e8400-e29b-41d4-a716-446655440002', 'Jane Smith', 'jane@example.com')
            ON CONFLICT (email) DO NOTHING;

            -- Insert sample projects if not exists
            INSERT INTO projects (id, name, description) VALUES
                ('660e8400-e29b-41d4-a716-446655440001', 'Project Alpha', 'First project'),
                ('660e8400-e29b-41d4-a716-446655440002', 'Project Beta', 'Second project')
            ON CONFLICT DO NOTHING;
        """;

        return pool.query(insertSampleSQL)
            .execute()
            .mapEmpty();
    }

    /**
     * Helper method to get configuration from environment variables or config or default
     */
    private String getConfigValue(String configKey, String envKey, String defaultValue) {
        // Priority: 1. Config 2. Environment variable 3. Default value
        if (config().containsKey(configKey)) {
            return config().getValue(configKey).toString();
        }
        String envValue = System.getenv(envKey);
        return envValue != null ? envValue : defaultValue;
    }
}
