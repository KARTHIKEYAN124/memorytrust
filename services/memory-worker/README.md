# MemoryTrust Memory Worker

Background job processor for MemoryTrust that handles Kafka events for memory lifecycle management, including candidate classification, vector indexing, conflict detection, repair coordination, and deletion processing.

## Features

- **Kafka Event Consumption**: Processes events from multiple Kafka topics
  - `MemoryCandidateReceived` - Extract embeddings, classify, validate
  - `MemoryCreated` - Index vectors, build graph relationships
  - `MemoryConflictDetected` - Analyze and validate conflicts
  - `MemoryRepairRequested` - Coordinate repair workflow
  - `MemoryDeletionRequested` - Process deletion, invalidate caches

- **Durable Job Processing**: Transactional outbox pattern for guaranteed delivery
- **Error Handling**: Dead-letter queue support with retry logic
- **Idempotent Operations**: Operation result tracking prevents duplicate processing
- **Health Checks**: HTTP endpoint for monitoring
- **Structured Logging**: Correlation IDs and operation tracking
- **Graceful Shutdown**: Proper cleanup and signal handling

## Architecture

### Event Processing Pipeline

```
Kafka Topic → Consumer → Job Manager → Event Handler → Services → Outbox → Kafka Topic
                              ↓
                        Idempotency Check
                              ↓
                        Retry Logic
                              ↓
                        Dead Letter Queue
```

### Core Components

1. **MemoryWorker**: Main orchestrator managing consumers and health checks
2. **EventHandlers**: Kafka event processing logic
3. **JobManager**: Durable job state management with transactional outbox
4. **EmbeddingService**: Vector extraction and similarity calculation
5. **CacheService**: Redis-based caching with TTL
6. **GraphService**: Memory relationship graph management

## Setup

### Prerequisites

- Python 3.11+
- PostgreSQL 13+
- Redis 6+
- Kafka 3+
- Docker (optional)

### Installation

```bash
# Clone repository
git clone https://github.com/[org]/memorytrust.git
cd memorytrust/services/memory-worker

# Install dependencies
pip install -e .

# Install development dependencies
pip install -e ".[dev]"
```

### Environment Configuration

```bash
# Copy environment template
cp .env.example .env

# Edit .env with your settings
nano .env
```

### Database Setup

```bash
# Run migrations
alembic upgrade head
```

## Running

### Local Development

```bash
# Start worker
python main.py

# Or with development settings
DEBUG=true LOG_LEVEL=DEBUG python main.py
```

### Docker

```bash
# Build image
docker build -t memorytrust-worker:latest .

# Run container
docker run -d \
  --name memory-worker \
  --env-file .env \
  -p 8001:8001 \
  memorytrust-worker:latest

# View logs
docker logs -f memory-worker

# Health check
curl http://localhost:8001/health
```

### Docker Compose

```yaml
# In docker-compose.yaml
memory-worker:
  build:
    context: services/memory-worker
    dockerfile: Dockerfile
  env_file: .env
  environment:
    - DB_HOST=postgres
    - REDIS_HOST=redis
    - KAFKA_BOOTSTRAP_SERVERS=kafka:9092
  ports:
    - "8001:8001"
  depends_on:
    - postgres
    - redis
    - kafka
```

## Configuration

Key environment variables:

| Variable | Default | Description |
|----------|---------|-------------|
| `ENVIRONMENT` | development | Execution environment |
| `LOG_LEVEL` | INFO | Logging level |
| `DB_HOST` | localhost | PostgreSQL host |
| `REDIS_HOST` | localhost | Redis host |
| `KAFKA_BOOTSTRAP_SERVERS` | localhost:9092 | Kafka bootstrap servers |
| `HEALTH_CHECK_PORT` | 8001 | Health check endpoint port |
| `JOB_MAX_RETRIES` | 3 | Max retries per job |
| `JOB_TIMEOUT` | 300 | Job processing timeout (seconds) |
| `CONFLICT_SIMILARITY_THRESHOLD` | 0.7 | Conflict detection threshold |

## API Endpoints

### Health Check

```bash
# Health status
curl http://localhost:8001/health

# Readiness check
curl http://localhost:8001/health/ready
```

Response:
```json
{
  "status": "healthy",
  "version": "0.1.0",
  "timestamp": "2024-01-01T12:00:00.000000"
}
```

## Event Processing

### MemoryCandidateReceived

**Input**: Memory candidate from API
**Processing**:
1. Extract embedding vector
2. Classify content
3. Validate for PII/injection
4. Calculate trust score

**Output**: Classification result published to outbox

### MemoryCreated

**Input**: Memory created event from core service
**Processing**:
1. Index embedding vector
2. Build graph relationships
3. Cache metadata
4. Create relationship edges

**Output**: Indexing result published to outbox

### MemoryConflictDetected

**Input**: Conflict detection from comparison engine
**Processing**:
1. Analyze conflict details
2. Determine severity
3. Generate repair recommendation
4. Create repair task

**Output**: Conflict analysis published to outbox

### MemoryRepairRequested

**Input**: Repair initiation from conflict handler
**Processing**:
1. Execute repair (merge/supersede/revert/update)
2. Update graph relationships
3. Invalidate caches
4. Publish repair completion

**Output**: Repair completion event published to outbox

### MemoryDeletionRequested

**Input**: Deletion request from core service
**Processing**:
1. Mark memory as deleted
2. Invalidate caches
3. Remove from graph
4. Update indices

**Output**: Deletion completion event published to outbox

## Job State Management

### Job Lifecycle

```
PENDING → PROCESSING → SUCCESS ✓
       ↘            ↙
         FAILED
           ↓
      RETRY (< max_retries)
           ↓
       DEAD_LETTER ✗
```

### Transactional Outbox Pattern

Ensures exactly-once delivery:

1. Job execution and outbox event creation in same transaction
2. Outbox publisher publishes events to Kafka
3. Failed publishes are retried
4. Old records are cleaned up after retention period

### Idempotency

Operation results are recorded with:
- **operation_id**: Unique identifier for the operation
- **workspace_id**: Multi-tenant isolation
- **operation_type**: Type of operation
- **result**: Cached result

If same operation_id is processed again, cached result is returned.

## Error Handling

### Retry Strategy

- **Backoff**: Exponential with jitter
- **Max retries**: 3 (configurable)
- **Initial backoff**: 5 seconds
- **Max backoff**: 300 seconds

### Dead Letter Queue

Failed jobs after max retries are sent to:
- Topic: `worker.dead-letter-queue`
- Payload: Original event + error message
- Action: Manual review and intervention

```bash
# Monitor dead letter queue
kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 \
  --topic worker.dead-letter-queue \
  --from-beginning
```

## Monitoring

### Logs

Structured JSON logs include:
- Correlation ID (trace across services)
- Operation ID (track specific operations)
- Timestamp and log level
- Service name and version
- Error details and stack traces

```bash
# Filter by correlation ID
grep "correlation_id=abc123" logs.json

# Monitor event processing
tail -f logs.json | grep "event_type"
```

### Metrics (via logs)

- `jobs_processed`: Total jobs processed
- `jobs_failed`: Total failed jobs
- `jobs_retried`: Total retried jobs
- `outbox_events_published`: Outbox events successfully published
- `processing_duration_ms`: Time to process event

### Health Checks

```bash
# Continuous health monitoring
watch -n 5 'curl -s http://localhost:8001/health | jq'

# Docker health status
docker inspect --format='{{.State.Health.Status}}' memory-worker
```

## Development

### Testing

```bash
# Run all tests
pytest

# Run with coverage
pytest --cov=src --cov-report=html

# Run specific test
pytest tests/test_event_handlers.py -v
```

### Code Quality

```bash
# Format code
black src/

# Lint
ruff check src/

# Type checking
mypy src/

# All checks
make lint
```

### Database Migrations

```bash
# Create new migration
alembic revision --autogenerate -m "Add new column"

# Apply migrations
alembic upgrade head

# Rollback last migration
alembic downgrade -1
```

## Troubleshooting

### Worker won't start

```bash
# Check database connectivity
psql -h localhost -U postgres -d memorytrust

# Check Redis connectivity
redis-cli ping

# Check Kafka connectivity
kafka-broker-api-versions.sh --bootstrap-server localhost:9092
```

### Jobs stuck in PROCESSING

```bash
# Check job status
select * from worker_jobs where status = 'PROCESSING';

# Reset stuck job
update worker_jobs set status = 'PENDING' where job_id = 'xxx';
```

### High memory usage

- Reduce `EMBEDDING_BATCH_SIZE`
- Reduce `KAFKA_MAX_POLL_RECORDS`
- Increase cleanup frequency (`JOB_CLEANUP_INTERVAL`)

### Dead letter queue buildup

```bash
# Count DLQ messages
kafka-consumer-groups.sh \
  --bootstrap-server localhost:9092 \
  --group memory-worker-group \
  --describe

# Analyze failed events
kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 \
  --topic worker.dead-letter-queue \
  --max-messages 10 \
  --from-beginning | jq
```

## Performance Tuning

### Consumer Performance

```bash
# Increase parallelism
KAFKA_MAX_POLL_RECORDS=500
KAFKA_GROUP_ID=memory-worker-group-1  # Multiple instances

# Adjust timeouts
KAFKA_CONSUMER_TIMEOUT_MS=10000
KAFKA_SESSION_TIMEOUT_MS=60000
```

### Processing Performance

```bash
# Batch operations
EMBEDDING_BATCH_SIZE=64

# Cache aggressively
REDIS_CACHE_TTL=7200

# Parallel processing
# (Deploy multiple worker instances)
```

### Database Performance

```bash
# Connection pooling
DB_POOL_SIZE=30
DB_MAX_OVERFLOW=20

# Query optimization
# (Add indexes via migrations)
```

## Security Considerations

1. **Environment Variables**: Store secrets in secure vault, not `.env` files
2. **Database**: Use SSL/TLS connections
3. **Redis**: Enable AUTH and SSL
4. **Kafka**: Configure SASL/SSL
5. **Logging**: Don't log sensitive data (PII, credentials)
6. **Multi-tenancy**: Always filter by workspace_id

## Contributing

1. Create feature branch from `main`
2. Implement with tests
3. Run code quality checks
4. Submit pull request
5. Ensure CI passes

## License

MIT

## Support

- Issues: GitHub Issues
- Architecture: See `docs/adr/`
- API: See `docs/api/`
- Security: See `SECURITY.md`
