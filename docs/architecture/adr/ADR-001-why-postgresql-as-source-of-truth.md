# ADR-001: PostgreSQL as Source of Truth

**Date**: 2026-12-29  
**Status**: Accepted  
**Affects**: Database architecture, data durability, consistency guarantees

## Context

MemoryTrust must maintain a single, authoritative source of truth for all memory data. The system handles sensitive information that cannot tolerate inconsistency or data loss. We evaluated multiple approaches:

1. **PostgreSQL as primary store** with Redis and Kafka as optional acceleration layers
2. **Event sourcing** with event log as source of truth, derived state in PostgreSQL
3. **Document database** (MongoDB) with eventual consistency
4. **Multiple databases** with application-layer synchronization
5. **Consensus-based distributed database** (CockroachDB, etcd)

## Decision

We selected **PostgreSQL as the single source of truth** with:
- Full ACID transactional guarantees
- PostgreSQL as the durable, authoritative store
- Redis as a read-through cache (not authoritative)
- Kafka as a durable event stream (not authoritative, but immutable)
- Neo4j as optional, derived index (not authoritative)

## Consequences

### Positive
- **Consistency**: ACID transactions guarantee no partial updates
- **Recoverability**: Backups are complete and queryable immediately
- **Debuggability**: PostgreSQL is the system of record for auditing
- **Simplicity**: Single schema, no synchronization between multiple sources
- **SQL Power**: Complex queries for analysis without additional tools
- **Multi-Version Concurrency**: Readers never block writers via MVCC
- **Established Ecosystem**: Mature tools, libraries, and operational practices
- **Vector Support**: pgvector extension provides native similarity search
- **Row-Level Security**: Built-in tenant isolation mechanisms
- **Backup Ecosystem**: Mature backup tools (pgBackRest, WAL-E, etc.)

### Negative
- **Write Scaling**: PostgreSQL single-writer architecture limits horizontal scale
- **Complexity**: Operational complexity increases with scale
- **Cost**: PostgreSQL instances more expensive at massive scale than document DBs
- **Latency**: Network round-trip to database cannot be eliminated
- **Cold Start**: Large result sets require full scan without caching

### Mitigation Strategies

**Write Scaling**:
- Use connection pooling (PgBouncer)
- Batch writes where possible
- Partition data by tenant (database per customer at scale)
- Read replicas for distributed reads

**Complexity**:
- Automated backups and recovery testing
- Infrastructure-as-Code for reproducibility
- Comprehensive monitoring and alerting
- Clear runbooks for common operations

**Latency**:
- Redis caching layer with strict invalidation
- Query optimization and proper indexing
- Connection pooling
- Asynchronous background processing

## Implementation Details

### Database Schema Principles
```sql
-- Source of truth: Every memory must be in PostgreSQL
CREATE TABLE memories (
  id BIGSERIAL PRIMARY KEY,
  workspace_id BIGINT NOT NULL,
  content TEXT NOT NULL,
  status memory_status NOT NULL,
  trust_score FLOAT NOT NULL,
  embedding vector(1536),  -- pgvector for similarity
  created_at TIMESTAMP NOT NULL,
  updated_at TIMESTAMP NOT NULL,
  CONSTRAINT fk_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id)
);

-- Full history preserved
CREATE TABLE memory_versions (
  id BIGSERIAL PRIMARY KEY,
  memory_id BIGINT NOT NULL,
  content TEXT NOT NULL,
  change_reason TEXT,
  created_at TIMESTAMP NOT NULL,
  CONSTRAINT fk_memory FOREIGN KEY (memory_id) REFERENCES memories(id)
);

-- Audit trail immutable
CREATE TABLE provenance_events (
  id BIGSERIAL PRIMARY KEY,
  memory_id BIGINT NOT NULL,
  event_type VARCHAR(100) NOT NULL,
  actor_id BIGINT NOT NULL,
  details JSONB NOT NULL,
  created_at TIMESTAMP NOT NULL
);
```

### Consistency Guarantees
1. **Transactional updates**: All related changes in single transaction
2. **Foreign key constraints**: Referential integrity enforced at database layer
3. **Check constraints**: Valid status transitions enforced
4. **Unique constraints**: No duplicate memories
5. **Optimistic locking**: Version column prevents lost updates

### Caching Strategy with PostgreSQL
```
1. Query hits Redis first (cache-aside)
2. If miss, query PostgreSQL
3. Store result in Redis with TTL
4. On write, invalidate cache entry
5. No stale data, reads always consistent
```

### Kafka as Immutable Event Stream
- Kafka does NOT contain the source of truth
- Kafka contains immutable log of state changes
- Events consumed by repair engine, analytics, etc.
- Event consumer can be reset and replayed from PostgreSQL state
- If Kafka partition is lost, nothing is lost (only acceleration cache)

## Alternatives Considered

### Event Sourcing
**Rejected because:**
- Requires application-layer projection logic (complexity)
- Snapshots needed for performance (re-introduces eventual consistency problem)
- Harder to debug ("what is current state?")
- Less familiar to Java/Spring developers
- PostgreSQL's MVCC + versioning tables achieves 90% of benefits

### MongoDB (Document Database)
**Rejected because:**
- Eventual consistency inappropriate for security-sensitive data
- Less mature full-text and vector search than pgvector
- Transactions less reliable than PostgreSQL
- Schema enforcement important for data quality

### CockroachDB
**Rejected because:**
- Adds operational complexity (distributed consensus)
- Higher cost and latency than PostgreSQL
- Not needed: single-region deployment doesn't require distributed DB
- Future expansion can use read replicas

### Application-Layer Synchronization
**Rejected because:**
- Increases bug surface
- Difficult to debug
- Race conditions inevitable
- Operational liability

## References

- PostgreSQL MVCC: https://www.postgresql.org/docs/current/mvcc.html
- pgvector: https://github.com/pgvector/pgvector
- PostgreSQL Row-Level Security: https://www.postgresql.org/docs/current/ddl-rowsecurity.html
- CAP Theorem and Consistency: https://en.wikipedia.org/wiki/CAP_theorem

## Related ADRs

- ADR-003: Kafka for durability
- ADR-004: Embedding and caching strategy
- ADR-005: Multi-tenancy approach
