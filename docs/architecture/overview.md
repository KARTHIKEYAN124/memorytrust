# MemoryTrust Architecture Overview

## System Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────┐
│                      External Systems & Agents                       │
│  (Claude, GPT, LangChain, LangGraph, Custom Agents, Personal Assist) │
└──────────────────────────────┬──────────────────────────────────────┘
                               │
                    ┌──────────┴──────────┐
                    │                     │
         ┌──────────▼─────────┐  ┌─────────▼─────────┐
         │   REST API (8080)  │  │   SDK / MCP       │
         │  (JSON over HTTP)  │  │  (TypeScript, Py) │
         └──────────┬─────────┘  └────────┬──────────┘
                    │                     │
                    └──────────┬──────────┘
                               │
         ┌─────────────────────▼──────────────────────┐
         │  API Gateway & Authentication Layer        │
         │  - OIDC Authentication                     │
         │  - JWT Token Generation & Validation       │
         │  - API Key Management                      │
         │  - Rate Limiting & Throttling              │
         └────────────┬─────────────────┬─────────────┘
                      │                 │
         ┌────────────▼─┐      ┌────────▼────────┐
         │  Auth Service │     │ Audit Service   │
         └────────────┬─┘      └────────┬────────┘
                      │                 │
         ┌────────────▼─────────────────▼─────────────────┐
         │   Memory Governance Engine (Core Service)      │
         │  ┌────────────────────────────────────────┐   │
         │  │  Memory Ingestion Pipeline             │   │
         │  │  - Input Validation                    │   │
         │  │  - Duplicate Detection                 │   │
         │  │  - Provenance Assignment               │   │
         │  │  - Security Screening (Injection)      │   │
         │  │  - Embedding Generation                │   │
         │  │  - Tensor Indexing                     │   │
         │  └────────────────────────────────────────┘   │
         │  ┌────────────────────────────────────────┐   │
         │  │  Memory Retrieval Engine               │   │
         │  │  - Query Understanding                 │   │
         │  │  - Semantic Search (Vector Similarity) │   │
         │  │  - Keyword Search (BM25)               │   │
         │  │  - Graph Traversal                     │   │
         │  │  - Reranking & Authority-Based Fusion  │   │
         │  │  - Temporal Filtering                  │   │
         │  │  - Authorization Checks                │   │
         │  └────────────────────────────────────────┘   │
         │  ┌────────────────────────────────────────┐   │
         │  │  Memory Management Layer               │   │
         │  │  - Memory Update & Versioning          │   │
         │  │  - Status Transitions                  │   │
         │  │  - Expiration & TTL Management         │   │
         │  │  - Soft & Hard Deletion                │   │
         │  │  - Recovery & Restoration              │   │
         │  └────────────────────────────────────────┘   │
         └────────────┬──────────────────┬────────────────┘
                      │                  │
         ┌────────────▼──┐    ┌──────────▼──────────┐
         │ AI Engine     │    │ Contradiction       │
         │ (FastAPI)     │    │ Detection Engine    │
         │               │    │ (Python ML/Vector)  │
         │ - Embeddings  │    │                     │
         │ - Semantic    │    │ - Conflict Analysis │
         │   Analysis    │    │ - Resolution        │
         │ - Repair      │    │ - Consensus Check   │
         │   Suggestions │    │                     │
         └────────────┬──┘    └──────┬──────────────┘
                      │             │
         ┌────────────▼─────────────▼─────────────┐
         │  Memory Intelligence Engine            │
         │  ┌──────────────────────────────────┐  │
         │  │ Provenance Tracking              │  │
         │  │ - Source Attribution             │  │
         │  │ - Chain of Custody               │  │
         │  │ - Derivation Graph               │  │
         │  │ - Modification History           │  │
         │  └──────────────────────────────────┘  │
         │  ┌──────────────────────────────────┐  │
         │  │ Trust Assessment & Scoring       │  │
         │  │ - Automated Validation           │  │
         │  │ - Multi-Factor Trust Score       │  │
         │  │ - Confidence Intervals           │  │
         │  │ - Gradual Degradation            │  │
         │  └──────────────────────────────────┘  │
         │  ┌──────────────────────────────────┐  │
         │  │ Repair Workflow                  │  │
         │  │ - Anomaly Detection              │  │
         │  │ - Root Cause Analysis            │  │
         │  │ - Evidence-Based Correction      │  │
         │  │ - Rollback Support               │  │
         │  └──────────────────────────────────┘  │
         └────────────┬──────────────────────────┘
                      │
         ┌────────────▼─────────────────────────┐
         │  Persistence & Caching Layer         │
         │                                      │
         │  ┌────────────────────────────────┐  │
         │  │ PostgreSQL (Source of Truth)   │  │
         │  │ - Memories (with pgvector)     │  │
         │  │ - Versions & History           │  │
         │  │ - Provenance Events            │  │
         │  │ - Security Incidents           │  │
         │  │ - Audit Logs                   │  │
         │  │ - User & Organization Mgmt     │  │
         │  │ - Access Control               │  │
         │  │ - Row-Level Security (RLS)     │  │
         │  └────────────────────────────────┘  │
         │  ┌────────────────────────────────┐  │
         │  │ Redis Cache                    │  │
         │  │ - Query Results                │  │
         │  │ - Embeddings Cache             │  │
         │  │ - Session Management           │  │
         │  │ - Rate Limit Counters          │  │
         │  └────────────────────────────────┘  │
         │  ┌────────────────────────────────┐  │
         │  │ Kafka Event Stream             │  │
         │  │ - Memory Created Events        │  │
         │  │ - Memory Updated Events        │  │
         │  │ - Conflict Detected Events     │  │
         │  │ - Repair Triggered Events      │  │
         │  │ - Deletion Requested Events    │  │
         │  │ - Security Incidents           │  │
         │  └────────────────────────────────┘  │
         │  ┌────────────────────────────────┐  │
         │  │ Neo4j (Optional)               │  │
         │  │ - Knowledge Graph              │  │
         │  │ - Relationship Analysis        │  │
         │  │ - Pattern Discovery            │  │
         │  │ - Dependency Tracking          │  │
         │  └────────────────────────────────┘  │
         └────────────┬──────────────────────────┘
                      │
         ┌────────────▼──────────────────────────┐
         │  Observability & Monitoring           │
         │                                       │
         │  - OpenTelemetry Instrumentation      │
         │  - Prometheus Metrics Export          │
         │  - Jaeger Distributed Tracing         │
         │  - Structured JSON Logging            │
         │  - Grafana Dashboards                 │
         │  - Alert Management                   │
         └───────────────────────────────────────┘
```

## Component Responsibilities

### API Gateway & Authentication
- **Responsibility**: Secure entry point for all external requests
- **Functions**:
  - OIDC-based user authentication
  - JWT token generation and validation
  - API key management and rotation
  - Rate limiting and throttling per user/key/IP
  - Request authentication and tenant context verification
  - Request/response logging for audit trail
  - Security header injection
  - CORS policy enforcement

### Memory Ingestion Pipeline
- **Responsibility**: Validate, process, and store new memories safely
- **Functions**:
  - Input schema validation
  - Content normalization
  - PII and credential detection
  - Prompt injection screening
  - Duplicate detection and deduplication
  - Semantic and content hashing
  - Provenance assignment
  - Trust score initialization
  - Embedding generation
  - Vector indexing in pgvector
  - Event publishing to Kafka
  - Cache invalidation

### Memory Retrieval Engine
- **Responsibility**: Find relevant memories efficiently and securely
- **Functions**:
  - Query parsing and understanding
  - Semantic search via vector similarity
  - Keyword search via BM25 or PostgreSQL full-text
  - Graph traversal for relationship-based retrieval
  - Temporal filtering (expiration, supersession)
  - Authorization verification
  - Quarantine status checking
  - Multi-strategy result fusion and reranking
  - Contradiction detection
  - Trust score filtering and ranking
  - Response formatting and redaction

### Provenance Tracking Engine
- **Responsibility**: Maintain verifiable source information
- **Functions**:
  - Source attribution for every memory
  - Derivation graph maintenance
  - Chain of custody tracking
  - Modification history recording
  - Version control
  - Audit event generation
  - Cross-reference validation
  - Rollback capability

### Trust Assessment & Scoring
- **Responsibility**: Calculate multi-factor trust scores
- **Functions**:
  - Source credibility assessment
  - Content consistency checking
  - Temporal validity evaluation
  - Conflict analysis
  - Automated validation
  - Manual review support
  - Confidence interval computation
  - Gradual trust degradation over time
  - Recovery from verified corrections

### Contradiction Detection Engine
- **Responsibility**: Identify conflicting memories
- **Functions**:
  - Semantic similarity comparison
  - Direct contradiction detection
  - Soft conflict identification
  - Context-aware analysis
  - Root cause analysis
  - Conflict resolution recommendations
  - Consensus finding
  - Automatic vs. manual review routing

### Repair Workflow Engine
- **Responsibility**: Detect and suggest corrections for corrupted memories
- **Functions**:
  - Anomaly detection
  - Drift identification
  - Pattern analysis
  - Evidence gathering
  - Correction suggestions
  - Rollback capability
  - Change validation
  - Recovery logging

### Deletion & Privacy Engine
- **Responsibility**: Secure and verifiable data removal
- **Functions**:
  - Deletion request authentication
  - Authorization verification
  - Scope validation
  - Cascading deletion tracking
  - Cross-system deletion verification
  - Audit trail maintenance
  - Backup retention management
  - GDPR/CCPA compliance

### Message Queue (Kafka)
- **Responsibility**: Distribute state-change events to consumers
- **Functions**:
  - Event publishing from core service
  - Event consumption by repair engine
  - Event consumption by analytics pipeline
  - Event consumption by search indexers
  - Event replay capability
  - Exactly-once delivery semantics
  - Partition management

### Database (PostgreSQL)
- **Responsibility**: Single source of truth for all persistent state
- **Functions**:
  - ACID transactional guarantees
  - Referential integrity enforcement
  - Row-level security for multi-tenancy
  - Full-text search indexing
  - Vector similarity search (pgvector)
  - Version control and history
  - Soft delete support
  - Foreign key constraints
  - Complex query support
  - Backup and recovery

### Cache (Redis)
- **Responsibility**: Speed up frequently accessed data
- **Functions**:
  - Query result caching
  - Embedding cache
  - Session management
  - Rate limit counter tracking
  - TTL-based expiration
  - Cache invalidation on updates
  - Distributed cache coordination

### Knowledge Graph (Neo4j - Optional)
- **Responsibility**: Maintain semantic relationships
- **Functions**:
  - Relationship indexing
  - Pattern matching
  - Dependency analysis
  - Graph traversal queries
  - Reachability analysis
  - Cycle detection
  - Influence scoring

## Data Flow

### Memory Creation Flow
```
1. External Agent sends POST /api/v1/memories
2. API Gateway validates authentication + authorization
3. Rate limiter checks quota
4. Ingestion Pipeline:
   - Validates input schema
   - Normalizes content
   - Detects PII/credentials
   - Screens for injection
   - Generates embedding
   - Checks for duplicates
   - Assigns provenance
   - Initializes trust score
5. Transaction begins:
   - Inserts Memory record
   - Creates MemoryVersion
   - Stores embedding in pgvector
   - Records ProvenanceEvent
   - Creates initial TrustAssessment
   - Commits transaction
6. Cache invalidation
7. Publishes MEMORY_CREATED event to Kafka
8. Returns memory object with ID and trust score
```

### Memory Retrieval Flow
```
1. External Agent sends POST /api/v1/memories/search
2. API Gateway validates authentication
3. Query Understanding:
   - Parses query string
   - Extracts semantic intent
   - Identifies temporal constraints
4. Parallel retrieval strategies:
   - Vector similarity search
   - Keyword/BM25 search
   - Graph traversal
5. For each candidate memory:
   - Check expiration status
   - Verify authorization
   - Confirm not quarantined
   - Calculate trust score
   - Rerank by authority
   - Detect contradictions
6. Merge and deduplicate results
7. Redact sensitive information
8. Audit log the query
9. Cache results
10. Return ranked list with conflict indicators
```

### Memory Update Flow
```
1. External Agent sends PUT /api/v1/memories/{id}
2. API Gateway validates auth
3. Load current Memory
4. Lock for update (optimistic locking)
5. Update Pipeline:
   - Validate new content
   - Check for conflicts
   - Calculate change impact
   - Assess repair vs. supersession
6. Transaction begins:
   - Create new MemoryVersion
   - Update Memory record
   - Calculate new embedding
   - Update pgvector
   - Record ProvenanceEvent
   - Update TrustAssessment
   - Commit transaction
7. Cache invalidation
8. Publish MEMORY_UPDATED event
9. Return updated memory
```

### Conflict Detection Flow
```
1. Scheduled job or on-demand request
2. Query all contradictory memory pairs
3. For each pair:
   - Calculate semantic similarity
   - Analyze temporal overlap
   - Check source credibility
   - Assess mutual impact
4. For each confirmed conflict:
   - Create ConflictRecord
   - Update both memories to CONTESTED
   - Publish CONFLICT_DETECTED event
   - Create notification for review
5. Repair engine consumes event and suggests resolution
6. Manual review or automatic resolution based on confidence
```

### Memory Deletion Flow
```
1. External Agent requests deletion
2. API Gateway validates auth/authorization
3. Deletion Pipeline:
   - Verify memory belongs to user
   - Find all related records
   - Find all versions
   - Find all embeddings
   - Check for derived memories
   - Verify no active references
4. Transaction begins:
   - Hard delete Memory
   - Hard delete all Versions
   - Delete pgvector embedding
   - Delete Redis cache entries
   - Remove Neo4j relationships
   - Delete all TrustAssessments
   - Commit transaction
5. Publish MEMORY_DELETED event
6. Invalidate all dependent caches
7. Record deletion in audit log
8. Send confirmation
9. Kafka consumer updates search index
10. Database backup retention policies apply
```

## Service Boundaries

### Memory Core Service (Java/Spring Boot)
- **Port**: 8080 (REST API)
- **Responsibilities**:
  - HTTP API endpoint handling
  - Authentication/authorization
  - Memory CRUD operations
  - Ingestion pipeline
  - Retrieval orchestration
  - Database transactions
  - Event publishing
  - Cache coordination
- **Dependencies**:
  - PostgreSQL (read/write)
  - Redis (read/write)
  - Kafka (write events)
  - AI Engine (via HTTP for embeddings)

### AI Engine Service (Python/FastAPI)
- **Port**: 8081 (HTTP API)
- **Responsibilities**:
  - Embedding generation
  - Semantic analysis
  - Repair suggestions
  - Contradiction detection
  - Anomaly detection
  - LLM-based classification
- **Dependencies**:
  - Sentence Transformers
  - Scikit-learn
  - FastAPI
  - PostgreSQL (read-only)
  - Redis (caching)

### Memory Worker Service (Java/Spring Boot)
- **Port**: Internal only
- **Responsibilities**:
  - Kafka event consumption
  - Batch repair workflows
  - Scheduled maintenance jobs
  - Long-running background tasks
  - Database cleanup
  - Index optimization
- **Dependencies**:
  - Kafka (read events)
  - PostgreSQL (read/write)
  - Redis
  - AI Engine

### Frontend (Next.js/React)
- **Port**: 3000 (HTTPS)
- **Responsibilities**:
  - User interface
  - Dashboard and visualization
  - Admin panels
  - Configuration
- **Dependencies**:
  - Memory Core API
  - Authentication service

### Database (PostgreSQL)
- **Port**: 5432 (private network only)
- **Responsibilities**:
  - Durable storage
  - Transactional consistency
  - Complex queries
  - Full-text search
  - Vector similarity search
  - Row-level security

### Cache (Redis)
- **Port**: 6379 (private network only)
- **Responsibilities**:
  - Performance optimization
  - Session management
  - Rate limiting
  - Cache-aside pattern

### Message Queue (Kafka)
- **Port**: 9092 (private network only)
- **Responsibilities**:
  - Durable event log
  - Service decoupling
  - Event-driven updates

### Knowledge Graph (Neo4j - Optional)
- **Port**: 7687 (private network only)
- **Responsibilities**:
  - Relationship indexing
  - Pattern matching
  - Dependency analysis

## Technology Decisions

**Why PostgreSQL as source of truth?** See ADR-001
**Why hybrid retrieval strategy?** See ADR-002
**Why Kafka for durability?** See ADR-003
**Why embedded caching?** See ADR-004
**Why multi-tenancy?** See ADR-005

## References

- [Architecture Decision Records (ADR)](./adr/)
- [API Specification](../api/)
- [Deployment Guide](../deployment/)
- [Security Model](../security/)
