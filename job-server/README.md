# Async Job Server

This is a job processing server that allows users to submit asynchronous jobs, processes them by calling an external service, and stores results in a database.

## Architecture

This project follows **Hexagonal Architecture** (using Ports and Adapters) to keep business logic independent of infrastructure concerns.

## Implemented User Stories

### Story 1: Submit Job

- Submit asynchronous jobs via REST API
- Immediate response with `jobId` and `status=PENDING`
- Background processing without blocking the API request
- Calls external mock service at `POST http://mock-external:8081/process`
- Stores results from external service in PostgreSQL database

### Story 2: Retrieve Job Status / Result

- Query job status and result via `GET /api/jobs/:jobId`
- Response includes `jobId`, `status` (PENDING, PROCESSING, COMPLETED, FAILED), results, and errors
- Tasks within a job are returned with their own `status`, `type`, and `metadata`
- Parallel fetching of tasks, user, and project data for efficient retrieval

### Story 3: Linked Entities

- Jobs reference a valid user (mandatory) and project (optional)
- User existence is validated before job creation (returns 404 if not found)
- Project existence is validated if provided (returns 404 if not found)
- Job retrieval returns full user info (name, email) and project info (name, description)
- Sample users and projects are auto-inserted on startup via SQL migrations

### Story 4: Async Processing

- Multiple jobs run in parallel using Vert.x `executeBlocking(ordered=false)`
- Failures, timeouts, or slow responses in one job do not block others
- External service client includes 30s timeout and 3 retries with exponential backoff
- Job results from `/process` are persisted in the database
- Full lifecycle logging (submission, processing, success, failure)

## Prerequisites

- Java 21
- Maven 3.9+
- Docker & Docker Compose

## Running the Application

### Option 1: Using Docker Compose (Recommended)

```bash
# Build and start all services
docker-compose up --build

# The services will be available at:
# - Job Server: http://localhost:8080
# - PostgreSQL: localhost:5432
# - Mock Service: http://localhost:8081
```

### Option 2: Local Development

```bash
# Start PostgreSQL and mock service
docker-compose up db mock-external

# Build the application
cd job-server
mvn clean package

# Run the application
java -jar target/job-server-1.0.0-fat.jar
```

## Running Tests

```bash
cd job-server
mvn test
```

Test coverage includes:
- **Domain entity tests**: `JobTest`, `TaskTest` - entity creation, state transitions
- **Application service tests**: `JobProcessingServiceTest` - all user stories
  - Job submission happy path (Story 1)
  - Immediate non-blocking response (Story 1)
  - Job submission without project (Story 1/3)
  - Job detail retrieval with tasks (Story 2)
  - Job detail without project (Story 2/3)
  - Job not found error (Story 2)
  - Invalid user validation (Story 3)
  - Invalid project validation (Story 3)

## API Endpoints

### Submit Job

```bash
POST /api/jobs
Content-Type: application/json

{
  "userId": "550e8400-e29b-41d4-a716-446655440001",
  "projectId": "660e8400-e29b-41d4-a716-446655440001",
  "parameters": {
    "key": "value"
  }
}
```

Response (201 Created):
```json
{
  "jobId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "status": "PENDING"
}
```

Error responses:
- `400` - Missing or invalid userId
- `404` - User or project not found

### Get Job Status / Detail

```bash
GET /api/jobs/{jobId}
```

Response (200 OK):
```json
{
  "jobId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "status": "COMPLETED",
  "parameters": { "key": "value" },
  "result": { "jobId": "...", "value": 42, "status": "DONE" },
  "createdAt": "2026-02-13T10:30:00Z",
  "updatedAt": "2026-02-13T10:30:05Z",
  "user": {
    "id": "550e8400-e29b-41d4-a716-446655440001",
    "name": "John Doe",
    "email": "john@example.com"
  },
  "project": {
    "id": "660e8400-e29b-41d4-a716-446655440001",
    "name": "Project Alpha",
    "description": "First project"
  },
  "tasks": [
    {
      "taskId": "b2c3d4e5-f6a7-8901-bcde-f12345678901",
      "type": "EXTERNAL_PROCESS",
      "status": "COMPLETED",
      "metadata": { "key": "value" },
      "result": { "jobId": "...", "value": 42, "status": "DONE" },
      "createdAt": "2026-02-13T10:30:00Z",
      "updatedAt": "2026-02-13T10:30:05Z"
    }
  ]
}
```

### Health Check

```bash
GET /health
```

Response: `OK`

## Sample Data

The application automatically creates sample users and projects on startup:

**Users:**
- `550e8400-e29b-41d4-a716-446655440001` - John Doe (john@example.com)
- `550e8400-e29b-41d4-a716-446655440002` - Jane Smith (jane@example.com)

**Projects:**
- `660e8400-e29b-41d4-a716-446655440001` - Project Alpha
- `660e8400-e29b-41d4-a716-446655440002` - Project Beta

## Example Usage

```bash
# Submit a job (with project)
curl -X POST http://localhost:8080/api/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "550e8400-e29b-41d4-a716-446655440001",
    "projectId": "660e8400-e29b-41d4-a716-446655440001",
    "parameters": {"task": "process data"}
  }'

# Submit a job (without project)
curl -X POST http://localhost:8080/api/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "550e8400-e29b-41d4-a716-446655440001",
    "parameters": {"task": "quick check"}
  }'

# Get job status and details (use jobId from previous response)
curl http://localhost:8080/api/jobs/{jobId}
```

## Design Decisions

### General
1. Job parameters and results are stored as JSONB for flexibility
2. Each job creates one task of type `EXTERNAL_PROCESS` (extensible for multi-task jobs)
3. This creates only a single instance of the application, thus avoiding any coordination between multiple/distributed application instances

### Async Processing (Story 4)

- Uses Vert.x's `executeBlocking(ordered=false)` for truly parallel job execution
- Each job runs independently - failures in one don't affect others
- Background worker lifecycle:
  1. Mark job + task as `PROCESSING`
  2. Call external service with timeout (30s) and retry (3 attempts, exponential backoff)
  3. On success: store result, mark job + task as `COMPLETED`
  4. On failure: store error message, mark job + task as `FAILED`

### Retry Strategy

- 3 retry attempts with exponential backoff (1s, 2s, 4s)
- 30-second timeout per request
- Retries on connection errors and non-200 responses
- After all retries exhausted, job is marked as FAILED with error details

### Database Schema

```sql
CREATE TABLE users (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE projects (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE jobs (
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

CREATE TABLE tasks (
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
```
