# Memory Worker Architecture

## Overview

The Memory Worker is a Kafka-driven background job processor for MemoryTrust that handles memory lifecycle events with guaranteed delivery, idempotent operations, and comprehensive error handling.

## System Design

```
┌─────────────────────────────────────────────────────────────────┐
│                     Kafka Topics (Input)                        │
│  ┌──────────────┬──────────────┬──────────────┬──────────────┐  │
│  │  Candidates  │   Created    │  Conflicts   │   Repairs    │  │
│  │   Received   │   Events     │  Detected    │ Requested    │  │
│  └──────────────┴──────────────┴──────────────┴──────────────┘  │
└─────────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────────┐
│                      MemoryWorker                               │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │                    Consumers (1 per topic)                │ │
│  │  - Kafka message polling                                  │ │
│  │  - Offset management                                      │ │
│  │  - Error handling                                         │ │
│  └────────────────────────────────────────────────────────────┘ │
│                              ↓                                   │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │               Message Processing Pipeline                 │ │
│  │  1. Create durable job record (idempotency key)          │ │
│  │  2. Check if operation already executed (idempotency)    │ │
│  │  3. Mark job as PROCESSING                               │ │
│  │  4. Execute event handler (with timeout)                 │ │
│  │  5. Create outbox event in same transaction              │ │
│  │  6. Mark job as SUCCESS                                  │ │
│  └────────────────────────────────────────────────────────────┘ │
│                              ↓                                   │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │                  Event Handlers                           │ │
│  │  ┌──────────────────────────────────────────────────────┐ │ │
│  │  │ handle_memory_candidate_received                    │ │ │
│  │  │ - Extract embeddings (EmbeddingService)            │ │ │
│  │  │ - Classify content                                 │ │ │
│  │  │ - Validate (PII, injection, trust score)          │ │ │
│  │  └──────────────────────────────────────────────────────┘ │ │
│  │                                                              │ │
│  │  ┌──────────────────────────────────────────────────────┐ │ │
│  │  │ handle_memory_created                              │ │ │
│  │  │ - Index embedding in vector DB                     │ │ │
│  │  │ - Build graph relationships (GraphService)         │ │ │
│  │  │ - Cache metadata (CacheService)                    │ │ │
│  │  └──────────────────────────────────────────────────────┘ │ │
│  │                                                              │ │
│  │  ┌──────────────────────────────────────────────────────┐ │ │
│  │  │ handle_memory_conflict_detected                    │ │ │
│  │  │ - Analyze conflict details                         │ │ │
│  │  │ - Calculate severity                               │ │ │
│  │  │ - Generate repair recommendations                  │ │ │
│  │  └──────────────────────────────────────────────────────┘ │ │
│  │                                                              │ │
│  │  ┌──────────────────────────────────────────────────────┐ │ │
│  │  │ handle_memory_repair_requested                     │ │ │
│  │  │ - Execute repair (merge/supersede/revert)         │ │ │
│  │  │ - Update graph relationships                       │ │ │
│  │  │ - Invalidate caches                                │ │ │
│  │  └──────────────────────────────────────────────────────┘ │ │
│  │                                                              │ │
│  │  ┌──────────────────────────────────────────────────────┐ │ │
│  │  │ handle_memory_deletion_requested                   │ │ │
│  │  │ - Mark memory as deleted in DB                     │ │ │
│  │  │ - Invalidate all related caches                    │ │ │
│  │  │ - Remove from graph                                │ │ │
│  │  └──────────────────────────────────────────────────────┘ │ │
│  └────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────────┐
│                    Background Tasks                             │
│  ┌────────────────┬──────────────┬──────────────────────────┐   │
│  │  Outbox        │  Job Retry   │  Cleanup Manager        │   │
│  │  Publisher     │  Manager     │  (old records)          │   │
│  │  (every 5s)    │  (every 10s) │  (every hour)           │   │
│  └────────────────┴──────────────┴──────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────────┐
│                 Persistent State (PostgreSQL)                   │
│  ┌──────────────┬──────────────┬────────────────────────────┐   │
│  │ worker_jobs  │ worker_outbox│ worker_idempotency        │   │
│  │  (job track) │  (guarantee  │ (operation tracking)      │   │
│  │              │   delivery)  │                            │   │
│  └──────────────┴──────────────┴────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────────┐
│                 Operational State (Redis)                       │
│  - Memory metadata cache                                        │
│  - Relationship graph (in-memory + redis)                      │
│  - Embedding cache                                              │
└─────────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────────┐
│              Kafka Topics (Output)                              │
│  ┌──────────────┬──────────────┬────────────────────────────┐   │
│  │ Classified   │ Indexed      │ Analyzed Conflicts         │   │
│  │ Memories     │ Memories     │ Repair Completions         │   │
│  │ Deletions    │ DLQ (errors) │ Deletion Completions       │   │
│  └──────────────┴──────────────┴────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
```

## Core Components

### 1. MemoryWorker (main orchestrator)

**File**: `src/worker.py`

**Responsibilities**:
- Initialize all services and components
- Create Kafka consumers for each topic
- Manage message processing lifecycle
- Run background tasks (outbox publisher, retry manager, cleanup)
- Provide health check HTTP endpoint
- Handle graceful shutdown

**Key Methods**:
- `initialize()`: Set up services and database
- `cleanup()`: Clean up resources
- `consume_events(topic, handler)`: Start consumer for topic
- `_process_message()`: Process single message with error handling
- `start_outbox_publisher()`: Background task for guaranteed delivery
- `start_job_retry_manager()`: Background task for failed job retry
- `start_cleanup_manager()`: Background task for old record cleanup

### 2. JobManager (durable state management)

**File**: `src/job_manager.py`

**Responsibilities**:
- Create job records for event processing
- Track job status (PENDING → PROCESSING → SUCCESS/DEAD_LETTER)
- Implement idempotency checking and recording
- Manage transactional outbox pattern
- Retrieve pending and unpublished events
- Clean up old records

**Transactional Outbox Pattern**:
```python
# Within same transaction:
1. Update job status
2. Create outbox event
3. Commit to DB
# Then:
4. Publish outbox event to Kafka
5. Mark outbox as published
```

**Idempotency**:
```python
# Check if operation already executed
existing_result = await job_manager.check_idempotency(operation_id, workspace_id)
if existing_result:
    return existing_result  # Return cached result

# Record operation for future calls
await job_manager.record_operation(operation_id, workspace_id, op_type, result)
```

### 3. EventHandlers (business logic)

**File**: `src/event_handlers.py`

**Responsibilities**:
- Implement processing logic for each event type
- Coordinate with services (embeddings, caching, graph)
- Create outbox events for downstream processing
- Record operations for idempotency

**Event Handlers**:
- `handle_memory_candidate_received()`: Classify and validate
- `handle_memory_created()`: Index and build relationships
- `handle_memory_conflict_detected()`: Analyze conflicts
- `handle_memory_repair_requested()`: Execute repair
- `handle_memory_deletion_requested()`: Process deletion

### 4. Services

#### EmbeddingService
- Load sentence transformer model
- Generate embeddings for text
- Calculate cosine similarity
- Support batch processing

#### CacheService
- Redis-backed caching
- TTL support
- Pattern-based invalidation
- Get/set/delete operations

#### GraphService
- In-memory directed graph (networkx)
- Add/remove nodes and relationships
- Find related memories
- Calculate paths between memories
- Update relationships after repairs

### 5. Database Layer

**Files**: `src/database.py`, `src/schemas.py`

**Tables**:
- `worker_jobs`: Job records with status tracking
- `worker_outbox`: Events for guaranteed delivery
- `worker_idempotency`: Operation results for idempotency

**Async SQLAlchemy**:
- PostgreSQL async driver (asyncpg)
- Connection pooling
- Session management

### 6. Kafka Client

**File**: `src/kafka_client.py`

**Responsibilities**:
- Create consumers for topics
- Send messages to Kafka
- Handle dead letter queue
- Error handling and retries

## Data Flow

### Memory Candidate Processing

```
MemoryCandidateReceived Event
         ↓
   Create Job Record
         ↓
  Check Idempotency
         ↓
  Extract Embedding (EmbeddingService)
         ↓
  Classify Memory
         ↓
  Validate Content
         ↓
  Create Outbox Event (ClassificationComplete)
         ↓
  Mark Job as SUCCESS
         ↓
  Outbox Publisher sends to Kafka
         ↓
  Downstream services consume
```

### Conflict Resolution

```
MemoryConflictDetected Event
         ↓
   Create Job Record
         ↓
  Check Idempotency
         ↓
  Analyze Conflict Details
         ↓
  Calculate Severity
         ↓
  Generate Repair Recommendation
         ↓
  Create Outbox Event (ConflictAnalyzed)
         ↓
  Mark Job as SUCCESS
         ↓
  Repair service picks up recommendation
         ↓
  MemoryRepairRequested Event
         ↓
  Execute Repair (merge/supersede/revert)
         ↓
  Update Graph Relationships
         ↓
  Invalidate Caches
         ↓
  Create Outbox Event (RepairComplete)
         ↓
  Mark Job as SUCCESS
```

## Error Handling Strategy

### Retry Logic

```
Job Processing Error
         ↓
  Record error in job
         ↓
  Increment retry_count
         ↓
  if retry_count < max_retries:
     Status = PENDING (will be retried)
  else:
     Status = DEAD_LETTER (manual intervention needed)
         ↓
  Exponential backoff before retry
  (5s, 10s, 20s, 40s, ... max 300s)
```

### Dead Letter Queue

Failed jobs (after max retries) are:
1. Sent to `worker.dead-letter-queue` topic
2. Include original event and error message
3. Require manual review
4. Can be manually reprocessed via admin API

### Idempotency for Retries

Each operation has unique `operation_id`:
- Based on memory ID, event type, workspace ID
- Operation result cached in `worker_idempotency` table
- Retries return cached result
- Prevents duplicate side effects

## Concurrency Model

### Multi-consumer Setup

```
                    Kafka Cluster
                    ┌─────────────┐
                    │ Topic: X    │
                    │ Partitions: │
                    │ P0, P1, P2  │
                    └─────────────┘
                    /      |      \
        ┌──────────┴───┬───┴───┬───┴──────────┐
        │              │       │              │
   Worker1(P0)    Worker2(P1) Worker3(P2)  Worker4(P0)
   
   Each partition assigned to 1 consumer at a time
   Rebalancing on new consumer/failure
```

### Async Processing

- Event loop per worker instance
- Concurrent task execution
- Timeout protection (300s default)
- Graceful cancellation on shutdown

## Failure Scenarios & Recovery

### Scenario 1: Job Processing Timeout

```
Job Status: PROCESSING > 300s
         ↓
  Timeout triggered
         ↓
  Record error: "Processing timeout"
         ↓
  Increment retry_count
         ↓
  Reset status to PENDING
         ↓
  Next cycle: Retry manager requeues
         ↓
  Handler processes again from beginning
```

**Mitigation**: Idempotency ensures safe retry

### Scenario 2: Database Connectivity Lost

```
Job Processing Error (DB error)
         ↓
  Catch exception
         ↓
  Determine: Retryable error (network)
         ↓
  Increment retry_count
         ↓
  Status = PENDING (will retry)
         ↓
  Next cycle: Retry when DB back online
```

### Scenario 3: Kafka Offset Commit Failed

```
Messages processed successfully
         ↓
  Offset commit fails
         ↓
  Next poll retrieves same messages again
         ↓
  Idempotency check returns cached result
         ↓
  No duplicate side effects
         ↓
  Offset eventually committed
```

### Scenario 4: Worker Crash

```
Worker Process Dies
         ↓
  Kubernetes/Docker restarts container
         ↓
  Kafka group rebalances
         ↓
  Consumer resumes from last committed offset
         ↓
  Processes remaining messages
         ↓
  Jobs with PROCESSING status stay PENDING
         ↓
  Retry manager picks them up
```

## Performance Characteristics

### Throughput

- Single worker: ~1,000-5,000 events/second (depends on handler complexity)
- Horizontal scaling: Add more worker instances
- Kafka partitions: Match or exceed worker count

### Latency

- Event to processing: <1 second (depends on consumer polling interval)
- Processing time: 100-500ms per event (depends on handler)
- End-to-end: 1-2 seconds typical

### Resource Usage

- Memory: ~500MB base + model memory (embeddings ~300MB)
- CPU: Depends on embedding batch size
- Network: ~100KB/sec (depends on message rate)
- Database: Connection pool of 20

## Scaling Considerations

### Horizontal Scaling

```yaml
# Deploy multiple worker instances
memory-worker-1:
  replicas: 3
  env: KAFKA_GROUP_ID=memory-worker-group

# Kafka automatically distributes partitions
# Each instance consumes subset of partitions
# Rebalancing on scale up/down
```

### Vertical Scaling

```env
# Increase batch sizes
KAFKA_MAX_POLL_RECORDS=500
EMBEDDING_BATCH_SIZE=64

# Increase connection pools
DB_POOL_SIZE=50
REDIS_MAX_CONNECTIONS=20

# Adjust consumer timeouts
KAFKA_CONSUMER_TIMEOUT_MS=10000
```

### Database Optimization

```sql
-- Indexes are created by migrations
CREATE INDEX idx_worker_jobs_status ON worker_jobs(status);
CREATE INDEX idx_worker_jobs_workspace_id ON worker_jobs(workspace_id);
CREATE INDEX idx_worker_outbox_published ON worker_outbox(published);

-- Periodic cleanup prevents table bloat
DELETE FROM worker_jobs 
WHERE status IN ('SUCCESS', 'DEAD_LETTER') 
AND completed_at < NOW() - INTERVAL '7 days';
```

## Operational Procedures

### Deployment

1. Run database migrations: `alembic upgrade head`
2. Build Docker image
3. Deploy worker instances
4. Verify health check: `curl http://localhost:8001/health`
5. Monitor logs for errors

### Monitoring

1. Health check endpoint (every 30s)
2. Log analysis (correlation IDs for tracing)
3. Kafka consumer lag monitoring
4. Database connection pool usage
5. Cache hit rates

### Troubleshooting

```bash
# Check job queue
SELECT * FROM worker_jobs WHERE status = 'PENDING' LIMIT 10;

# Check dead letter queue
kafka-console-consumer.sh --topic worker.dead-letter-queue --from-beginning

# Check consumer lag
kafka-consumer-groups.sh --describe --group memory-worker-group

# Manual job retry
UPDATE worker_jobs SET status = 'PENDING' WHERE job_id = 'xxx';
```

### Maintenance

1. Clean up old jobs (automated, weekly)
2. Rebalance Kafka partitions if needed
3. Update embedding models as needed
4. Monitor and tune memory/CPU usage
5. Regular backups of job/outbox tables
