# Phase 9: Self-Repairing Memory Engine

## Overview

Phase 9 implements a comprehensive self-repairing memory engine for MemoryTrust that enables automatic detection, analysis, and correction of corrupted or poisoned memories. The system uses a knowledge graph to track dependencies, implements multiple repair strategies, and maintains a complete audit trail of all repairs.

## Architecture

### Core Components

1. **MemoryRepairService** (500+ lines)
   - Orchestrates the entire repair workflow
   - Identifies and validates repair candidates
   - Selects optimal repair strategies
   - Applies corrections atomically
   - Revalidates cascading dependencies
   - Records complete audit trail

2. **KnowledgeGraphService** (400+ lines)
   - Manages memory relationships and dependencies
   - Creates and maintains graph nodes for memories
   - Tracks relationships between memories
   - Finds downstream impacts of corruption
   - Detects circular dependencies
   - Rebuilds graph projections for consistency

3. **RepairJob Entity**
   - Represents a single repair operation
   - Tracks original and proposed content
   - Manages approval workflows
   - Records execution and history
   - Links to affected versions and incidents

4. **RepairJobRepository**
   - Custom queries for repair job discovery
   - Status-based filtering
   - Strategy-based queries
   - Approval workflow support
   - Historical tracking

5. **RepairController** (300+ lines)
   - REST endpoints for repair operations
   - Approval workflow endpoints
   - History and statistics endpoints
   - Status monitoring endpoints

## Repair Strategies

```java
public enum RepairStrategy {
    RESTORE_PREVIOUS_VERSION,      // Restore from verified history
    CORRECT_WITH_EVIDENCE,         // Apply evidence-based correction
    SUPERSEDE_OUTDATED,            // Mark old versions as superseded
    SPLIT_MERGED_MEMORIES,         // Separate incorrectly merged memories
    MERGE_DUPLICATES,              // Consolidate duplicate entries
    REMOVE_UNSUPPORTED_INFERENCES, // Strip unsupported conclusions
    RECALCULATE_TRUST,             // Recalculate trust scores
    QUARANTINE_AFFECTED            // Isolate suspicious memories
}
```

## Repair Workflow

### 1. Detection Phase
```
Memory Corruption Detected
    ↓
API Call: POST /api/v1/repairs
    ↓
MemoryRepairService.repairCorruptedMemory()
```

### 2. Analysis Phase
```
Identify Repair Candidates
    ↓
- Analyze version history
- Check evidence quality
- Evaluate trust assessments
- Consider memory relationships
    ↓
Validate Candidates Against Evidence
```

### 3. Strategy Selection Phase
```
Select Best Strategy
    ↓
- Prioritize by confidence score
- Consider strategy applicability
- Evaluate impact scope
    ↓
Create RepairJob entity
```

### 4. Approval Phase (Conditional)
```
Check if Approval Required
    ↓
- Critical memories → Require approval
- High-impact strategies → Require approval
- Other repairs → Auto-approve
    ↓
If Required:
    ├→ POST /api/v1/repairs/{id}/approve
    └→ POST /api/v1/repairs/{id}/reject
```

### 5. Execution Phase
```
Apply Repair Correction
    ↓
- Create version backup
- Update memory content
- Update content hash
- Link repair to version
    ↓
Revalidate Dependencies
    ↓
Record Repair History
```

## API Endpoints

### Initiate Repair
```
POST /api/v1/repairs
Content-Type: application/json

{
  "memoryId": 1,
  "reason": "Memory corrupted by prompt injection",
  "strategy": "RESTORE_PREVIOUS_VERSION",
  "evidence": "...",
  "requiresApproval": false
}

Response: 201 Created
{
  "id": 1,
  "jobId": "job-uuid",
  "memoryId": 1,
  "status": "PENDING",
  "strategy": "RESTORE_PREVIOUS_VERSION",
  "createdAt": "2024-01-15T10:30:00Z"
}
```

### Get Repair Status
```
GET /api/v1/repairs/{jobId}

Response: 200 OK
{
  "jobId": "job-uuid",
  "memoryId": 1,
  "status": "AWAITING_APPROVAL",
  "strategy": "RESTORE_PREVIOUS_VERSION",
  "approvalRequired": true,
  "approverId": null,
  "approvalRequestedAt": "2024-01-15T10:30:00Z"
}
```

### Approve Repair
```
POST /api/v1/repairs/{jobId}/approve
Content-Type: application/json

{
  "approverId": "user-123",
  "notes": "Evidence looks valid",
  "approved": true
}

Response: 200 OK
```

### Reject Repair
```
POST /api/v1/repairs/{jobId}/reject
Content-Type: application/json

{
  "approverId": "user-123",
  "reason": "Insufficient evidence",
  "approved": false
}

Response: 200 OK
```

### Execute Repair
```
POST /api/v1/repairs/{jobId}/execute?userId=user-123

Response: 200 OK
{
  "status": "COMPLETED",
  "completedAt": "2024-01-15T10:35:00Z",
  "dependenciesRevalidatedCount": 3
}
```

### List Pending Repairs
```
GET /api/v1/repairs/pending?page=0&size=20

Response: 200 OK
[
  {
    "jobId": "job-uuid",
    "memoryId": 1,
    "status": "AWAITING_APPROVAL",
    "strategy": "RESTORE_PREVIOUS_VERSION",
    "createdAt": "2024-01-15T10:30:00Z"
  }
]
```

### Get Memory Repair History
```
GET /api/v1/memories/{memoryId}/repair-history?page=0&size=20

Response: 200 OK
{
  "memoryId": 1,
  "externalId": "mem-001",
  "totalRepairs": 5,
  "completedRepairs": 4,
  "failedRepairs": 1,
  "pendingRepairs": 0,
  "lastRepairAt": "2024-01-15T10:35:00Z",
  "repairs": [
    {
      "jobId": "job-uuid",
      "strategy": "RESTORE_PREVIOUS_VERSION",
      "status": "COMPLETED",
      "createdAt": "2024-01-15T10:30:00Z",
      "completedAt": "2024-01-15T10:35:00Z",
      "initiatedBy": "admin",
      "executedBy": "system",
      "dependenciesRevalidatedCount": 3
    }
  ]
}
```

### List Repairs by Strategy
```
GET /api/v1/repairs/by-strategy/RESTORE_PREVIOUS_VERSION?workspaceId=1&page=0&size=20

Response: 200 OK
{
  "content": [...],
  "totalElements": 15,
  "totalPages": 1
}
```

### Get Repair Statistics
```
GET /api/v1/repairs/stats/{workspaceId}

Response: 200 OK
{
  "pending": 5,
  "awaitingApproval": 2,
  "completed": 45,
  "failed": 3,
  "total": 55
}
```

## Knowledge Graph Operations

### Create Memory Node
```java
knowledgeGraphService.createMemoryNode(memory);
// Initializes graph metadata for the memory
// Records creation timestamp and relationship counts
```

### Create Relationship
```java
knowledgeGraphService.createRelationship("depends_on", sourceMemory, targetMemory);
// Creates directed relationship between memories
// Updates metadata tracking
// Creates MemoryConflict entity
```

### Track Dependencies
```java
Set<Long> dependencies = knowledgeGraphService.trackDependencies(memory);
// Returns all memories this memory depends on
// Analyzes bidirectional relationships
```

### Find Downstream Impact
```java
Set<Long> affectedMemories = knowledgeGraphService.findDownstreamImpact(memoryId);
// BFS traversal to find all affected memories
// Returns set of dependent memory IDs
// Used for cascading updates
```

### Invalidate Dependent Memory
```java
int count = knowledgeGraphService.invalidateDependentMemory(corruptedMemoryId);
// Marks all dependent memories as CONTESTED
// Prevents use of corrupted data
// Returns count of invalidated memories
```

### Detect Cycles
```java
Set<Long> cycleNodes = knowledgeGraphService.detectCycles();
// DFS-based cycle detection
// Returns all memory IDs involved in cycles
// Helps identify problematic graph structure
```

### Rebuild Graph Projection
```java
int updateCount = knowledgeGraphService.rebuildGraphProjection(workspaceId);
// Clears all existing relationships
// Rebuilds from scratch
// Expensive operation for consistency checks
```

## Data Models

### RepairJob Entity
```java
RepairJob {
  id: Long
  jobId: String (unique)
  memory: Memory (ManyToOne)
  workspace: Workspace (ManyToOne)
  status: RepairStatus
  strategy: RepairStrategy
  originalContent: String
  originalContentHash: String
  proposedCorrection: String
  proposedHash: String
  evidence: String
  reasoning: String
  approvalRequired: Boolean
  approverId: String
  approvalRequestedAt: LocalDateTime
  approvalRespondedAt: LocalDateTime
  approvalNotes: String
  initiatedBy: String
  executedBy: String
  createdAt: LocalDateTime
  completedAt: LocalDateTime
  relatedVersion: MemoryVersion (ManyToOne)
  relatedIncident: SecurityIncident (ManyToOne)
  executionLog: String
  dependenciesRevalidatedCount: Long
}
```

### RepairStatus Enum
```java
PENDING              // Initial state, not yet processed
AWAITING_APPROVAL    // Waiting for manual approval
APPROVED             // Approved and ready to execute
REJECTED             // Rejected by approver
IN_PROGRESS          // Currently executing
COMPLETED            // Successfully completed
FAILED               // Execution failed
CANCELLED            // User cancelled
ROLLED_BACK          // Rolled back due to error
ARCHIVED             // Archived for history
```

## Service Integration

### ProvenanceService Integration
Repair operations automatically record provenance events:

```java
provenanceService.recordRepairInitiation(memory, repairJob, actor);
provenanceService.recordRepairApproval(memory, repairJob, approverId);
provenanceService.recordRepairApplied(memory, repairJob, actor);
```

### Kafka Events
Repair events published for monitoring:
- `repair.initiated`
- `repair.approved`
- `repair.rejected`
- `repair.completed`
- `repair.failed`

## Error Handling

### Transactional Safety
- All database operations within @Transactional boundaries
- Atomic updates prevent partial repairs
- Rollback on any failure during execution

### Validation
- Repair candidates validated against evidence
- Hash verification prevents invalid corrections
- Dependency checks prevent cascading issues

### Logging
- Comprehensive logging at DEBUG and INFO levels
- Error traces captured for diagnostics
- Repair history preserved for audit

## Testing

### Unit Tests
- **MemoryRepairServiceTest**: 500+ lines
  - Repair initiation and orchestration
  - Strategy selection logic
  - Approval workflows
  - Dependency revalidation
  - History recording

- **KnowledgeGraphServiceTest**: 300+ lines
  - Graph node creation
  - Relationship management
  - Dependency tracking
  - Downstream impact analysis
  - Cycle detection

- **RepairControllerTest**: 400+ lines
  - REST endpoint validation
  - Request/response mapping
  - Error handling
  - Status transitions

### Integration Tests
- **MemoryRepairIntegrationTest**: 400+ lines
  - Full workflow testing
  - Database persistence
  - Relationship validation
  - Graph rebuilding

## Performance Considerations

### Indexes
Database indexes on:
- `repair_jobs.memory_id`
- `repair_jobs.workspace_id`
- `repair_jobs.status`
- `repair_jobs.strategy`
- `repair_jobs.created_at`

### Query Optimization
- Lazy loading for relationships
- Pagination support in list endpoints
- Batch processing for cascading updates

### Caching
- Stateless service design
- No in-memory caching of graph structure
- Database as source of truth

## Security

### Access Control
- All endpoints require authentication
- Approval workflows enforce separation of duties
- Audit trail tracks all operations

### Data Integrity
- Hash verification prevents tampering
- Version history prevents rollback attacks
- Conflict detection identifies poisoning

### Sensitive Operations
- Critical memory repairs require approval
- High-impact strategies require approval
- All changes logged to provenance

## Future Enhancements

1. **Automated Repair Triggering**
   - Automatic detection of corrupted memories
   - Policy-based repair execution

2. **Machine Learning Integration**
   - ML-based repair candidate scoring
   - Confidence prediction improvements

3. **Distributed Repairs**
   - Multi-workspace repair coordination
   - Cross-tenant dependency tracking

4. **Advanced Analytics**
   - Repair success rate analysis
   - Strategy effectiveness metrics
   - Corruption pattern detection

## Troubleshooting

### No Repair Candidates Found
- Check memory version history
- Verify MemoryTrustAssessments exist
- Review memory metadata

### Repair Execution Fails
- Check database constraints
- Verify content hash calculation
- Review dependency relationships

### Approval Stuck
- Check approver user ID validity
- Verify repair job status
- Review approval logs

## References

- Entity Models: `com.memorytrust.core.entity.*`
- Services: `com.memorytrust.core.service.*`
- Controllers: `com.memorytrust.core.controller.*`
- Tests: `com.memorytrust.core.service.*Test.java`
- DTOs: `com.memorytrust.core.dto.RepairDTO`
