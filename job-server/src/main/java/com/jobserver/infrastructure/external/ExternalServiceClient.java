package com.jobserver.infrastructure.external;

import com.jobserver.application.ports.ExternalServicePort;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.client.WebClient;
import io.vertx.ext.web.client.WebClientOptions;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * HTTP client adapter for calling the external mock service.
 * Includes timeout and retry logic for resilience.
 */
public class ExternalServiceClient implements ExternalServicePort {

    private static final Logger LOGGER = Logger.getLogger(ExternalServiceClient.class.getName());
    private static final int TIMEOUT_MS = 30_000;
    private static final int MAX_RETRIES = 3;
    private static final int RETRY_DELAY_MS = 1_000;

    private final WebClient client;
    private final Vertx vertx;

    public ExternalServiceClient(Vertx vertx, String host, int port) {
        this.vertx = vertx;

        WebClientOptions options = new WebClientOptions()
            .setDefaultHost(host)
            .setDefaultPort(port)
            .setConnectTimeout(TIMEOUT_MS)
            .setIdleTimeout(TIMEOUT_MS / 1000);

        this.client = WebClient.create(vertx, options);
    }

    @Override
    public Future<Object> processJob(UUID jobId) {
        return processWithRetry(jobId, 0);
    }

    private Future<Object> processWithRetry(UUID jobId, int attempt) {
        JsonObject requestBody = new JsonObject()
            .put("jobId", jobId.toString());

        return client
            .post("/process")
            .timeout(TIMEOUT_MS)
            .sendJsonObject(requestBody)
            .map(response -> {
                if (response.statusCode() == 200) {
                    return (Object) response.bodyAsJsonObject().getMap();
                } else {
                    throw new RuntimeException(
                        "External service returned status: " + response.statusCode());
                }
            })
            .recover(error -> {
                if (attempt < MAX_RETRIES - 1) {
                    LOGGER.log(Level.WARNING,
                        "External call failed for job " + jobId + " (attempt " + (attempt + 1)
                            + "/" + MAX_RETRIES + "): " + error.getMessage());

                    // Exponential backoff: 1s, 2s, 4s
                    long delay = RETRY_DELAY_MS * (long) Math.pow(2, attempt);

                    return Future.<Object>future(promise ->
                        vertx.setTimer(delay, id ->
                            processWithRetry(jobId, attempt + 1)
                                .onComplete(promise)
                        )
                    );
                }

                LOGGER.log(Level.SEVERE,
                    "External call failed for job " + jobId + " after " + MAX_RETRIES
                        + " attempts: " + error.getMessage());
                return Future.failedFuture(error);
            });
    }
}
