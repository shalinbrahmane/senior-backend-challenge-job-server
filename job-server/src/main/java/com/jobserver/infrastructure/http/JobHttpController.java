package com.jobserver.infrastructure.http;

import com.jobserver.application.JobProcessingService;
import com.jobserver.domain.*;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.BodyHandler;

import java.util.UUID;

/**
 * HTTP REST API adapter (input adapter).
 * Handles HTTP requests and delegates to application service.
 */
public class JobHttpController {

    private final JobProcessingService jobService;

    public JobHttpController(JobProcessingService jobService) {
        this.jobService = jobService;
    }

    public Router createRouter(Router router) {
        router.post("/api/jobs").handler(BodyHandler.create()).handler(this::submitJob);
        
        router.get("/api/jobs/:jobId").handler(this::getJob);

        return router;
    }

    /**
     * POST /api/jobs - Submit a new job
     * Story 1: Submission immediately returns jobId and status=PENDING
     * Story 3: Validates userId (mandatory) and projectId (optional)
     */
    private void submitJob(RoutingContext ctx) {
        try {
            JsonObject body = ctx.body().asJsonObject();

            if (body == null || body.getString("userId") == null) {
                ctx.response()
                    .setStatusCode(400)
                    .putHeader("content-type", "application/json")
                    .end(new JsonObject()
                        .put("error", "userId is required")
                        .encode());
                return;
            }

            UUID userId = UUID.fromString(body.getString("userId"));
            UUID projectId = body.getString("projectId") != null
                ? UUID.fromString(body.getString("projectId"))
                : null;
            Object parameters = body.getValue("parameters");

            jobService.submitJob(userId, projectId, parameters)
                .onSuccess(job -> {
                    JsonObject response = new JsonObject()
                        .put("jobId", job.getId().toString())
                        .put("status", job.getStatus().name());

                    ctx.response()
                        .setStatusCode(201)
                        .putHeader("content-type", "application/json")
                        .end(response.encode());
                })
                .onFailure(error -> {
                    String message = error.getMessage();
                    int statusCode = 500;

                    if (message != null && (message.contains("not found"))) {
                        statusCode = 404;
                    }

                    ctx.response()
                        .setStatusCode(statusCode)
                        .putHeader("content-type", "application/json")
                        .end(new JsonObject()
                            .put("error", message)
                            .encode());
                });
        } catch (IllegalArgumentException e) {
            ctx.response()
                .setStatusCode(400)
                .putHeader("content-type", "application/json")
                .end(new JsonObject()
                    .put("error", "Invalid request: " + e.getMessage())
                    .encode());
        }
    }

    /**
     * GET /api/jobs/:jobId - Get job status, result, tasks, user and project details
     * Story 2: Returns job with tasks and their own status/metadata
     * Story 3: Returns associated user and project information
     */
    private void getJob(RoutingContext ctx) {
        try {
            UUID jobId = UUID.fromString(ctx.pathParam("jobId"));

            jobService.getJobDetail(jobId)
                .onSuccess(detail -> {
                    JsonObject response = jobDetailToJson(detail);

                    ctx.response()
                        .setStatusCode(200)
                        .putHeader("content-type", "application/json")
                        .end(response.encode());
                })
                .onFailure(error -> {
                    ctx.response()
                        .setStatusCode(404)
                        .putHeader("content-type", "application/json")
                        .end(new JsonObject()
                            .put("error", "Job not found")
                            .encode());
                });
        } catch (IllegalArgumentException e) {
            ctx.response()
                .setStatusCode(400)
                .putHeader("content-type", "application/json")
                .end(new JsonObject()
                    .put("error", "Invalid job ID")
                    .encode());
        }
    }

    private JsonObject jobDetailToJson(JobDetail detail) {
        Job job = detail.getJob();
        JsonObject json = new JsonObject()
            .put("jobId", job.getId().toString())
            .put("status", job.getStatus().name())
            .put("createdAt", job.getCreatedAt().toString())
            .put("updatedAt", job.getUpdatedAt().toString());

        if (job.getParameters() != null) {
            json.put("parameters", job.getParameters());
        }
        if (job.getResult() != null) {
            json.put("result", job.getResult());
        }
        if (job.getErrorMessage() != null) {
            json.put("error", job.getErrorMessage());
        }

        // User information
        User user = detail.getUser();
        if (user != null) {
            json.put("user", new JsonObject()
                .put("id", user.getId().toString())
                .put("name", user.getName())
                .put("email", user.getEmail()));
        }

        // Project information
        Project project = detail.getProject();
        if (project != null) {
            json.put("project", new JsonObject()
                .put("id", project.getId().toString())
                .put("name", project.getName())
                .put("description", project.getDescription()));
        }

        // Tasks with their own status and metadata
        JsonArray tasksArray = new JsonArray();
        if (detail.getTasks() != null) {
            for (Task task : detail.getTasks()) {
                JsonObject taskJson = new JsonObject()
                    .put("taskId", task.getId().toString())
                    .put("type", task.getType())
                    .put("status", task.getStatus().name())
                    .put("createdAt", task.getCreatedAt().toString())
                    .put("updatedAt", task.getUpdatedAt().toString());

                if (task.getMetadata() != null) {
                    taskJson.put("metadata", task.getMetadata());
                }
                if (task.getResult() != null) {
                    taskJson.put("result", task.getResult());
                }
                if (task.getErrorMessage() != null) {
                    taskJson.put("error", task.getErrorMessage());
                }

                tasksArray.add(taskJson);
            }
        }
        json.put("tasks", tasksArray);

        return json;
    }
}
