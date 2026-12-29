# MemoryTrust REST API Reference

**Base URL**: `https://api.memorytrust.dev/api/v1`  
**Current Version**: 1.0  
**Authentication**: Bearer Token (JWT) or API Key

## Authentication

### Login (Get JWT Token)

```bash
curl -X POST https://api.memorytrust.dev/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "user@example.com",
    "password": "secure_password"
  }'
```

**Response** (200 OK):
```json
{
  "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refresh_token": "refresh_token_here",
  "expires_in": 900,
  "token_type": "Bearer"
}
```

### Create API Key

```bash
curl -X POST https://api.memorytrust.dev/api/v1/auth/api-keys \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "My Integration",
    "scopes": ["memory.read", "memory.write"]
  }'
```

**Response** (201 Created):
```json
{
  "id": "key_123abc",
  "key": "sk_live_1234567890abcdefghijk",
  "name": "My Integration",
  "scopes": ["memory.read", "memory.write"],
  "created_at": "2026-12-29T14:30:00Z",
  "last_used_at": null
}
```

**Using API Key**:
```bash
curl -X GET https://api.memorytrust.dev/api/v1/memories \
  -H "Authorization: ApiKey sk_live_1234567890abcdefghijk"
```

## Memory Management

### Create Memory

```bash
curl -X POST https://api.memorytrust.dev/api/v1/memories \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "content": "User prefers async/await for concurrency in Python",
    "category": "PREFERENCE",
    "trust_level": "MEDIUM",
    "source_type": "DIRECT_USER_STATEMENT",
    "agent_id": "agent_xyz",
    "tags": ["programming", "python", "concurrency"],
    "metadata": {
      "conversation_id": "conv_123",
      "confidence": "0.95"
    },
    "expires_at": "2027-12-29T14:30:00Z"
  }'
```

**Response** (201 Created):
```json
{
  "id": "mem_789abc",
  "external_id": "uuid_v4",
  "content": "User prefers async/await for concurrency in Python",
  "category": "PREFERENCE",
  "trust_level": "MEDIUM",
  "trust_score": 0.65,
  "status": "CANDIDATE",
  "agent_id": "agent_xyz",
  "source_type": "DIRECT_USER_STATEMENT",
  "tags": ["programming", "python", "concurrency"],
  "metadata": {"conversation_id": "conv_123", "confidence": "0.95"},
  "created_at": "2026-12-29T14:30:00Z",
  "updated_at": "2026-12-29T14:30:00Z",
  "expires_at": "2027-12-29T14:30:00Z"
}
```

### Get Memory

```bash
curl -X GET https://api.memorytrust.dev/api/v1/memories/mem_789abc \
  -H "Authorization: Bearer $TOKEN"
```

**Response** (200 OK):
```json
{
  "id": "mem_789abc",
  "content": "User prefers async/await...",
  "status": "ACTIVE",
  "trust_score": 0.75,
  "created_at": "2026-12-29T14:30:00Z",
  "version": 2,
  "is_verified": true,
  "is_expired": false
}
```

### Update Memory

```bash
curl -X PUT https://api.memorytrust.dev/api/v1/memories/mem_789abc \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "content": "User prefers async/await and asyncio libraries",
    "category": "PREFERENCE",
    "reason": "Clarified library preference"
  }'
```

**Response** (200 OK):
```json
{
  "id": "mem_789abc",
  "content": "User prefers async/await and asyncio libraries",
  "status": "ACTIVE",
  "version": 3,
  "created_at": "2026-12-29T14:30:00Z",
  "updated_at": "2026-12-29T14:35:00Z"
}
```

### Delete Memory

```bash
curl -X DELETE https://api.memorytrust.dev/api/v1/memories/mem_789abc \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "reason": "Incorrect information"
  }'
```

**Response** (204 No Content)

### List Memories

```bash
curl -X GET "https://api.memorytrust.dev/api/v1/memories?status=ACTIVE&limit=20&offset=0" \
  -H "Authorization: Bearer $TOKEN"
```

**Query Parameters**:
- `status`: ACTIVE, CANDIDATE, REJECTED, CONTESTED, EXPIRED, SUPERSEDED, DELETION_PENDING, DELETED
- `category`: GENERAL, CONVERSATION, CONTEXT, INSTRUCTION, CONSTRAINT, PREFERENCE, FACT, OPERATION, TEMPORARY, CRITICAL
- `trust_level`: UNVERIFIED, LOW, MEDIUM, HIGH, CRITICAL
- `agent_id`: Filter by agent (optional)
- `limit`: Max results (1-100, default 20)
- `offset`: Pagination offset (default 0)
- `sort_by`: created_at, updated_at, trust_score (default created_at)

**Response** (200 OK):
```json
{
  "data": [
    {
      "id": "mem_789abc",
      "content": "...",
      "status": "ACTIVE",
      "trust_score": 0.75,
      "created_at": "2026-12-29T14:30:00Z"
    }
  ],
  "pagination": {
    "limit": 20,
    "offset": 0,
    "total": 150,
    "has_more": true
  }
}
```

## Search & Retrieval

### Search Memories

```bash
curl -X POST https://api.memorytrust.dev/api/v1/memories/search \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "query": "What programming languages does the user prefer?",
    "strategy": "hybrid",
    "limit": 10,
    "include_contested": false,
    "min_trust_score": 0.5
  }'
```

**Parameters**:
- `query`: Search query (semantic)
- `strategy`: "semantic", "keyword", "hybrid", "graph" (default: "hybrid")
- `limit`: Max results (1-100, default 10)
- `include_contested`: Include conflicting memories (default: false)
- `min_trust_score`: Minimum trust threshold (0-1, default 0.0)
- `filters`: Additional filters (agent_id, category, etc.)

**Response** (200 OK):
```json
{
  "results": [
    {
      "id": "mem_789abc",
      "content": "User prefers async/await...",
      "relevance_score": 0.95,
      "trust_score": 0.75,
      "strategy_scores": {
        "semantic": 0.98,
        "keyword": 0.90,
        "authority": 0.65
      },
      "has_conflict": false,
      "created_at": "2026-12-29T14:30:00Z"
    }
  ],
  "total_results": 15,
  "search_query_id": "sq_123def",
  "execution_time_ms": 145
}
```

### Get Memory History (Versions)

```bash
curl -X GET "https://api.memorytrust.dev/api/v1/memories/mem_789abc/versions?limit=20" \
  -H "Authorization: Bearer $TOKEN"
```

**Response** (200 OK):
```json
{
  "memory_id": "mem_789abc",
  "versions": [
    {
      "version_number": 3,
      "content": "User prefers async/await and asyncio libraries",
      "changed_by": "user_456",
      "change_reason": "Clarified library preference",
      "created_at": "2026-12-29T14:35:00Z"
    },
    {
      "version_number": 2,
      "content": "User prefers async/await for concurrency",
      "changed_by": "agent_xyz",
      "change_reason": "Updated from conversation",
      "created_at": "2026-12-29T14:32:00Z"
    }
  ]
}
```

### Get Memory Dependencies (Knowledge Graph)

```bash
curl -X GET "https://api.memorytrust.dev/api/v1/memories/mem_789abc/dependencies?max_depth=3" \
  -H "Authorization: Bearer $TOKEN"
```

**Response** (200 OK):
```json
{
  "memory_id": "mem_789abc",
  "dependencies": [
    {
      "id": "mem_111",
      "content": "User uses Python for backend",
      "relationship": "RELATED_TO",
      "depth": 1,
      "trust_score": 0.80
    },
    {
      "id": "mem_222",
      "content": "User is a backend engineer",
      "relationship": "DERIVED_FROM",
      "depth": 2,
      "trust_score": 0.65
    }
  ],
  "depends_on_count": 2,
  "depended_by_count": 5
}
```

## Trust & Verification

### Get Trust Assessment

```bash
curl -X GET https://api.memorytrust.dev/api/v1/memories/mem_789abc/trust \
  -H "Authorization: Bearer $TOKEN"
```

**Response** (200 OK):
```json
{
  "memory_id": "mem_789abc",
  "trust_score": 0.75,
  "trust_level": "HIGH",
  "assessment": {
    "source_credibility": 0.80,
    "consistency_score": 0.72,
    "temporal_validity": 0.75,
    "verification_status": "VERIFIED"
  },
  "factors": {
    "source_type": 0.85,
    "age": 0.70,
    "conflict_count": 0.65
  },
  "last_verified_at": "2026-12-29T12:00:00Z",
  "confidence_interval": [0.70, 0.80]
}
```

### Request Verification

```bash
curl -X POST https://api.memorytrust.dev/api/v1/memories/mem_789abc/verify \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "verification_type": "MANUAL_REVIEW",
    "notes": "Verified with user"
  }'
```

**Response** (202 Accepted):
```json
{
  "verification_id": "ver_456xyz",
  "memory_id": "mem_789abc",
  "status": "PENDING",
  "requested_at": "2026-12-29T14:30:00Z"
}
```

## Conflicts & Contradictions

### List Conflicts

```bash
curl -X GET "https://api.memorytrust.dev/api/v1/conflicts?limit=20&status=PENDING" \
  -H "Authorization: Bearer $TOKEN"
```

**Query Parameters**:
- `status`: PENDING, RESOLVED, DISMISSED (default: PENDING)
- `severity`: LOW, MEDIUM, HIGH, CRITICAL
- `limit`: Max results (default 20)

**Response** (200 OK):
```json
{
  "conflicts": [
    {
      "id": "conf_789",
      "memory_a_id": "mem_111",
      "memory_b_id": "mem_222",
      "memory_a_content": "User prefers async/await",
      "memory_b_content": "User prefers callbacks",
      "conflict_type": "DIRECT_CONTRADICTION",
      "severity": "HIGH",
      "confidence": 0.92,
      "status": "PENDING",
      "detected_at": "2026-12-29T14:30:00Z"
    }
  ],
  "total": 15
}
```

### Get Conflict Details

```bash
curl -X GET https://api.memorytrust.dev/api/v1/conflicts/conf_789 \
  -H "Authorization: Bearer $TOKEN"
```

**Response** (200 OK):
```json
{
  "id": "conf_789",
  "memory_a": {
    "id": "mem_111",
    "content": "User prefers async/await",
    "trust_score": 0.80
  },
  "memory_b": {
    "id": "mem_222",
    "content": "User prefers callbacks",
    "trust_score": 0.70
  },
  "analysis": {
    "conflict_type": "DIRECT_CONTRADICTION",
    "semantic_similarity": 0.92,
    "temporal_overlap": true,
    "likely_resolution": "memory_a_is_correct"
  },
  "repair_suggestions": [
    {
      "action": "DELETE",
      "target_memory_id": "mem_222",
      "reasoning": "Older, lower trust score, contradicts newer memory"
    }
  ]
}
```

### Resolve Conflict

```bash
curl -X POST https://api.memorytrust.dev/api/v1/conflicts/conf_789/resolve \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "resolution": "KEEP_A_DELETE_B",
    "notes": "User confirmed they prefer async/await"
  }'
```

**Response** (200 OK):
```json
{
  "conflict_id": "conf_789",
  "status": "RESOLVED",
  "resolution": "KEEP_A_DELETE_B",
  "affected_memories": ["mem_222"],
  "resolved_at": "2026-12-29T14:30:00Z"
}
```

## Repair & Recovery

### Request Memory Repair

```bash
curl -X POST https://api.memorytrust.dev/api/v1/memories/mem_789abc/repair \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "reason": "ANOMALY_DETECTED",
    "details": "Memory differs significantly from recent contexts"
  }'
```

**Response** (202 Accepted):
```json
{
  "repair_id": "rep_123",
  "memory_id": "mem_789abc",
  "status": "PENDING",
  "requested_at": "2026-12-29T14:30:00Z",
  "suggestions": [
    {
      "type": "UPDATE",
      "content": "User prefers async/await and asyncio libraries",
      "confidence": 0.88,
      "reasoning": "Extracted from recent conversations"
    }
  ]
}
```

### Get Repair Status

```bash
curl -X GET https://api.memorytrust.dev/api/v1/repairs/rep_123 \
  -H "Authorization: Bearer $TOKEN"
```

**Response** (200 OK):
```json
{
  "id": "rep_123",
  "memory_id": "mem_789abc",
  "status": "COMPLETED",
  "action_taken": "UPDATE",
  "old_content": "User prefers async/await",
  "new_content": "User prefers async/await and asyncio libraries",
  "created_at": "2026-12-29T14:30:00Z",
  "completed_at": "2026-12-29T14:35:00Z"
}
```

## Audit & Compliance

### Get Audit Trail

```bash
curl -X GET "https://api.memorytrust.dev/api/v1/audit?resource_id=mem_789abc&limit=50" \
  -H "Authorization: Bearer $TOKEN"
```

**Query Parameters**:
- `resource_id`: Filter by resource (memory ID)
- `resource_type`: MEMORY, CONFLICT, REPAIR, VERIFICATION
- `action_type`: CREATE, UPDATE, DELETE, VERIFY, REPAIR
- `start_date`, `end_date`: Date range (ISO 8601)
- `limit`: Max results (default 50)

**Response** (200 OK):
```json
{
  "events": [
    {
      "id": "aud_456",
      "resource_type": "MEMORY",
      "resource_id": "mem_789abc",
      "action": "UPDATE",
      "actor": "user_123",
      "actor_type": "USER",
      "details": {
        "field_changed": "content",
        "old_value": "...",
        "new_value": "..."
      },
      "timestamp": "2026-12-29T14:35:00Z"
    }
  ],
  "total": 150
}
```

### Export User Data (GDPR)

```bash
curl -X POST https://api.memorytrust.dev/api/v1/users/me/export \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "format": "json"
  }'
```

**Response** (202 Accepted):
```json
{
  "export_id": "exp_789",
  "status": "PENDING",
  "format": "json",
  "created_at": "2026-12-29T14:30:00Z",
  "download_url": "https://api.memorytrust.dev/exports/exp_789/download"
}
```

## Error Responses

### Error Codes

```
200 OK              - Success
201 Created         - Resource created
202 Accepted        - Async operation accepted
204 No Content      - Success, no response body

400 Bad Request     - Invalid parameters
401 Unauthorized    - Missing/invalid authentication
403 Forbidden       - Insufficient permissions
404 Not Found       - Resource not found
409 Conflict        - State conflict (e.g., duplicate)
429 Too Many Requests - Rate limit exceeded
500 Internal Server Error - Server error
```

### Error Response Format

```bash
curl -X POST https://api.memorytrust.dev/api/v1/memories \
  -H "Authorization: Bearer invalid_token" \
  -d '{}'
```

**Response** (401 Unauthorized):
```json
{
  "error": {
    "code": "UNAUTHORIZED",
    "message": "Invalid authentication token",
    "details": "Token has expired",
    "request_id": "req_123abc",
    "timestamp": "2026-12-29T14:30:00Z"
  }
}
```

## Rate Limiting

All endpoints are rate limited:

```
Free Plan: 100 requests/minute per API key
Pro Plan: 1,000 requests/minute per API key
Enterprise: Custom limits
```

**Rate Limit Headers**:
```
X-RateLimit-Limit: 100
X-RateLimit-Remaining: 95
X-RateLimit-Reset: 1735490100
```

## Pagination

Endpoints returning lists use standard pagination:

```json
{
  "data": [...],
  "pagination": {
    "limit": 20,
    "offset": 0,
    "total": 500,
    "has_more": true
  }
}
```

**Cursor-based pagination** (alternative):
```json
{
  "data": [...],
  "pagination": {
    "cursor": "cur_123abc",
    "has_more": true
  }
}
```

## Webhooks

### Create Webhook

```bash
curl -X POST https://api.memorytrust.dev/api/v1/webhooks \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://your-domain.com/webhooks/memories",
    "events": ["memory.created", "conflict.detected"],
    "active": true
  }'
```

**Response** (201 Created):
```json
{
  "id": "wh_123",
  "url": "https://your-domain.com/webhooks/memories",
  "events": ["memory.created", "conflict.detected"],
  "active": true,
  "secret": "whsec_1234567890abcdef"
}
```

### Webhook Events

```json
{
  "id": "evt_123",
  "type": "memory.created",
  "created": 1735490400,
  "data": {
    "id": "mem_789abc",
    "content": "...",
    "status": "ACTIVE"
  }
}
```

## SDK Examples

### Python

```python
from memorytrust import MemoryTrust

client = MemoryTrust(api_key="sk_live_...")

# Create memory
memory = client.memories.create(
    content="User prefers async/await",
    category="PREFERENCE",
    source_type="DIRECT_USER_STATEMENT"
)

# Search
results = client.memories.search(
    query="programming preferences"
)

# Get trust
trust = client.memories.get_trust(memory.id)
print(f"Trust score: {trust.trust_score}")
```

### TypeScript

```typescript
import { MemoryTrust } from '@memorytrust/sdk';

const client = new MemoryTrust({
  apiKey: 'sk_live_...'
});

// Create memory
const memory = await client.memories.create({
  content: 'User prefers async/await',
  category: 'PREFERENCE',
  sourceType: 'DIRECT_USER_STATEMENT'
});

// Search
const results = await client.memories.search({
  query: 'programming preferences'
});

// Get conflicts
const conflicts = await client.conflicts.list({
  status: 'PENDING'
});
```

## References

- [API Specification (OpenAPI/Swagger)](./openapi.yaml)
- [SDK Documentation](../../packages/sdk/)
- [Authentication Guide](./auth.md)
- [Error Handling](./errors.md)
