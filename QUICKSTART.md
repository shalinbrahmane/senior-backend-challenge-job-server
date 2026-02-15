# Quick Start Guide

## Build and Run

```bash
# From project root
docker-compose up --build

# Wait for all services to start, then test:
curl http://localhost:8080/health
```

## Submit Your First Job

```bash
# Submit a job
curl -X POST http://localhost:8080/api/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "550e8400-e29b-41d4-a716-446655440001",
    "projectId": "660e8400-e29b-41d4-a716-446655440001",
    "parameters": {"task": "process data"}
  }'

# Response: {"jobId":"...","status":"PENDING"}

# Check job status (replace {jobId} with actual ID from response)
curl http://localhost:8080/api/jobs/{jobId}
```

## Run Tests

```bash
cd job-server
docker run --rm -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-21 mvn test
```

## Sample IDs

Use these pre-created IDs for testing:

**Users:**
- `550e8400-e29b-41d4-a716-446655440001` (John Doe)
- `550e8400-e29b-41d4-a716-446655440002` (Jane Smith)

**Projects:**
- `660e8400-e29b-41d4-a716-446655440001` (Project Alpha)
- `660e8400-e29b-41d4-a716-446655440002` (Project Beta)
