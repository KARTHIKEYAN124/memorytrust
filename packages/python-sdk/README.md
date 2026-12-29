# MemoryTrust Python SDK

Production-ready Python SDK for interacting with the MemoryTrust API.

## Installation

```bash
pip install memorytrust
```

## Quick Start

### Synchronous Client

```python
from memorytrust import MemoryTrust
from memorytrust.models import SearchQuery, MemoryStatus

# Initialize client
client = MemoryTrust(
    api_base_url="https://api.memorytrust.io",
    api_key="your-api-key"
)

# Add a memory
memory = client.add_memory(
    agent_id="agent-001",
    content="User prefers decaffeinated coffee",
    tags=["user-preferences", "beverages"]
)

# Search memories
query = SearchQuery(
    query="coffee preferences",
    tags=["user-preferences"],
    limit=10
)
results = client.search_memories(query)

# Get memory details
memory = client.get_memory(memory.id)

# Update memory
updated = client.update_memory(
    memory.id,
    content="User now prefers regular coffee",
    tags=["user-preferences", "beverages", "updated"]
)

# Verify memory integrity
verification = client.verify_memory(memory.id)
print(f"Memory is valid: {verification.is_valid}")
print(f"Trust score: {verification.confidence}")

# Get memory history
history = client.get_memory_history(memory.id)
for entry in history:
    print(f"v{entry.version}: {entry.content}")

# Report a conflict
conflict = client.report_conflict(
    agent_id="agent-001",
    memory_ids=[memory.id],
    conflict_type="CONTRADICTION",
    description="Memory contradicts recent observation"
)

# Request repair
repair = client.request_repair(
    memory_id=memory.id,
    agent_id="agent-001",
    repair_type="VERIFY",
    description="Verify memory against latest data",
    priority="HIGH"
)

# Delete memory
client.delete_memory(memory.id, reason="User requested deletion")

# Close client
client.close()
```

### Using Context Manager

```python
from memorytrust import MemoryTrust

with MemoryTrust(
    api_base_url="https://api.memorytrust.io",
    api_key="your-api-key"
) as client:
    memory = client.add_memory(
        agent_id="agent-001",
        content="Important memory"
    )
    print(memory.id)
```

### Asynchronous Client

```python
import asyncio
from memorytrust import AsyncMemoryTrust

async def main():
    async with AsyncMemoryTrust(
        api_base_url="https://api.memorytrust.io",
        api_key="your-api-key"
    ) as client:
        # Add memory
        memory = await client.add_memory(
            agent_id="agent-001",
            content="Async memory"
        )
        
        # Search memories
        from memorytrust.models import SearchQuery
        query = SearchQuery(query="async", limit=5)
        results = await client.search_memories(query)
        
        # Verify memory
        verification = await client.verify_memory(memory.id)
        print(f"Valid: {verification.is_valid}")
        
        # Get trust assessment
        assessment = await client.get_trust_assessment(memory.id)
        print(f"Trust score: {assessment.trust_score}")

asyncio.run(main())
```

## Configuration

### API Base URL

```python
# Production
client = MemoryTrust(
    api_base_url="https://api.memorytrust.io",
    api_key="key"
)

# Local development
client = MemoryTrust(
    api_base_url="http://localhost:8080",
    api_key="dev-key"
)
```

### Advanced Options

```python
client = MemoryTrust(
    api_base_url="https://api.memorytrust.io",
    api_key="key",
    timeout=60.0,  # Request timeout in seconds
    max_retries=3,  # Number of retries for failed requests
    calls_per_minute=60  # Rate limiting
)
```

## Error Handling

```python
from memorytrust import (
    MemoryTrust,
    ValidationError,
    NotFoundError,
    ConflictError,
    RateLimitError,
    APIError
)

try:
    memory = client.add_memory(
        agent_id="",  # Invalid: empty agent_id
        content="Test"
    )
except ValidationError as e:
    print(f"Validation error: {e.message} on field {e.field}")

try:
    memory = client.get_memory("non-existent-id")
except NotFoundError as e:
    print(f"Memory not found: {e.resource_type} {e.resource_id}")

try:
    conflict = client.report_conflict(...)
except ConflictError as e:
    print(f"Conflict detected: {e.conflict_id}")
    print(f"Affected memories: {e.affected_memories}")

try:
    result = client.search_memories(query)
except RateLimitError as e:
    print(f"Rate limited. Retry after {e.retry_after} seconds")

try:
    result = client.search_memories(query)
except APIError as e:
    print(f"API error: {e.message}")
    print(f"Status: {e.status_code}")
    print(f"Response: {e.response_body}")
```

## Models

### Memory

```python
from memorytrust.models import Memory, MemoryStatus, TrustLevel

memory = Memory(
    id="550e8400-e29b-41d4-a716-446655440000",
    agent_id="agent-001",
    content="Memory content",
    tags=["tag1", "tag2"],
    provenance={
        "source_id": "source-001",
        "source_type": "conversation",
        "captured_at": datetime.now(),
        "captured_by": "agent-001",
        "checksum": "abc123"
    },
    status=MemoryStatus.ACTIVE,
    trust_level=TrustLevel.HIGH,
    created_at=datetime.now(),
    updated_at=datetime.now()
)
```

### Search Query

```python
from memorytrust.models import SearchQuery, MemoryStatus, TrustLevel
from datetime import datetime, timedelta

query = SearchQuery(
    query="search term",
    tags=["tag1", "tag2"],
    status=MemoryStatus.ACTIVE,
    trust_level_min=TrustLevel.MEDIUM,
    created_after=datetime.now() - timedelta(days=30),
    created_before=datetime.now(),
    limit=20,
    offset=0
)
```

### Trust Assessment

```python
from memorytrust.models import MemoryTrustAssessment, TrustLevel

assessment = MemoryTrustAssessment(
    memory_id="...",
    trust_score=0.85,
    trust_level=TrustLevel.HIGH,
    factors={
        "source_reliability": 0.9,
        "consistency": 0.8,
        "age": 0.7
    },
    assessed_at=datetime.now(),
    assessment_valid_until=datetime.now() + timedelta(days=30)
)
```

## Methods

### add_memory

Add a new memory to the system.

```python
memory = client.add_memory(
    agent_id="agent-001",
    content="Memory content",
    tags=["tag1", "tag2"],
    provenance={
        "source_id": "source-123",
        "source_type": "conversation"
    },
    expires_at=datetime.now() + timedelta(days=30)
)
```

### search_memories

Search for memories matching criteria.

```python
results = client.search_memories(
    SearchQuery(query="search term", limit=20)
)
print(f"Found {results.total_count} memories")
for memory in results.memories:
    relevance = results.relevance_scores.get(str(memory.id), 0)
    print(f"{memory.content[:50]}... (relevance: {relevance})")
```

### get_memory

Retrieve a specific memory by ID.

```python
memory = client.get_memory("memory-id")
print(memory.content)
print(memory.trust_level)
```

### update_memory

Update an existing memory.

```python
memory = client.update_memory(
    "memory-id",
    content="Updated content",
    status=MemoryStatus.SUPERSEDED
)
```

### delete_memory

Request deletion of a memory.

```python
client.delete_memory(
    "memory-id",
    reason="User requested deletion"
)
```

### verify_memory

Verify memory integrity and validity.

```python
result = client.verify_memory(
    "memory-id",
    verification_method="CRYPTOGRAPHIC"
)
if result.is_valid:
    print(f"Memory valid with {result.confidence} confidence")
```

### get_memory_history

Get the change history of a memory.

```python
history = client.get_memory_history("memory-id", limit=10)
for entry in history:
    print(f"v{entry.version}: {entry.change_reason}")
    print(f"Changed by {entry.changed_by} at {entry.changed_at}")
```

### report_conflict

Report a detected memory conflict.

```python
conflict = client.report_conflict(
    agent_id="agent-001",
    memory_ids=["memory-1", "memory-2"],
    conflict_type="CONTRADICTION",
    description="Memories contain contradictory information",
    evidence={"observation": "current state"}
)
```

### request_repair

Request repair of a conflicted or damaged memory.

```python
repair = client.request_repair(
    memory_id="memory-id",
    agent_id="agent-001",
    repair_type="VERIFY",
    description="Verify against external source",
    proposed_content="Corrected content",
    priority="HIGH"
)
```

### get_trust_assessment

Get the trust assessment for a memory.

```python
assessment = client.get_trust_assessment("memory-id")
print(f"Trust score: {assessment.trust_score}")
print(f"Trust level: {assessment.trust_level}")
print(f"Factors: {assessment.factors}")
```

## Retry Logic

The SDK automatically retries failed requests with exponential backoff:

- Max retries: 3 (configurable)
- Initial delay: 1 second
- Max delay: 10 seconds
- Backoff multiplier: 2x

Retryable errors:
- Network errors
- 5xx server errors

Non-retryable errors:
- 4xx client errors
- Validation errors
- Authentication errors

## Rate Limiting

The SDK includes rate limiting to prevent overwhelming the API:

```python
# Default: 60 calls per minute
client = MemoryTrust(
    api_base_url="...",
    api_key="...",
    calls_per_minute=100  # Custom rate limit
)
```

Rate limit errors include retry-after information:

```python
try:
    result = client.search_memories(query)
except RateLimitError as e:
    print(f"Retry after {e.retry_after} seconds")
```

## Logging

Configure logging to debug SDK behavior:

```python
import logging

logging.basicConfig(level=logging.DEBUG)
logger = logging.getLogger("memorytrust")
```

Log messages include:
- API requests and responses
- Retry attempts
- Error details
- Rate limiting info

## Testing

```bash
# Install test dependencies
pip install -e ".[dev]"

# Run tests
pytest

# With coverage
pytest --cov=memorytrust

# Specific test file
pytest tests/test_client.py

# Specific test
pytest tests/test_client.py::test_add_memory
```

## Production Checklist

- [ ] Use HTTPS for API base URL
- [ ] Store API key securely (env vars, secrets manager)
- [ ] Handle all exception types
- [ ] Implement retry logic for transient failures
- [ ] Monitor memory usage (SDK creates in-memory caches)
- [ ] Use connection pooling
- [ ] Log important operations
- [ ] Implement timeouts appropriate for your use case
- [ ] Test error handling paths
- [ ] Review memory lifecycle (creation, updates, deletion)

## Support

For issues, feature requests, or questions:

- GitHub Issues: https://github.com/memorytrust/memorytrust-sdk-python/issues
- Documentation: https://docs.memorytrust.io
- Email: sdk-support@memorytrust.io
