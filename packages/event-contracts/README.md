# MemoryTrust Event Contracts

Type-safe event definitions for MemoryTrust Kafka event streaming.

## Overview

Event contracts define the shape and schema of all events published and consumed in the MemoryTrust system. This ensures consistency and enables reliable event handling across all services.

## Event Types

### Memory Lifecycle Events

#### MemoryCandidateReceived
Triggered when a new memory candidate is submitted for processing.

```python
from memorytrust.events import MemoryCandidateReceived, Source
from uuid import uuid4
from datetime import datetime

event = MemoryCandidateReceived(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    agent_id="agent-001",
    content="Memory content",
    source=Source(
        id="source-123",
        type="conversation",
        url="https://example.com/conversation/123"
    )
)
```

#### MemoryCreated
Triggered when a memory is successfully created and stored.

```python
from memorytrust.events import MemoryCreated, TrustLevel

event = MemoryCreated(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    agent_id="agent-001",
    content="Memory content",
    trust_level=TrustLevel.HIGH,
    tags=["tag1", "tag2"]
)
```

#### MemoryVerified
Triggered when a memory passes verification.

```python
from memorytrust.events import MemoryVerified

event = MemoryVerified(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    trust_score=0.95,
    verification_method="CRYPTOGRAPHIC",
    is_valid=True
)
```

### Conflict Events

#### MemoryConflictDetected
Triggered when conflicting memories are detected.

```python
from memorytrust.events import MemoryConflictDetected, ConflictType, Severity

event = MemoryConflictDetected(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    conflict_id=uuid4(),
    agent_id="agent-001",
    memory_ids=[uuid4(), uuid4()],
    conflict_type=ConflictType.CONTRADICTION,
    severity=Severity.HIGH,
    description="Memories contain contradictory information"
)
```

#### MemoryQuarantined
Triggered when a suspicious memory is quarantined.

```python
from memorytrust.events import MemoryQuarantined, QuarantineReason

event = MemoryQuarantined(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    quarantine_reason=QuarantineReason.SUSPECTED_POISONING,
    reason="Memory detected as potentially poisoned"
)
```

#### MemoryTrustUpdated
Triggered when a memory's trust level changes.

```python
from memorytrust.events import MemoryTrustUpdated, TrustLevel

event = MemoryTrustUpdated(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    previous_trust_level=TrustLevel.MEDIUM,
    new_trust_level=TrustLevel.HIGH,
    trust_score=0.85,
    factors={
        "source_reliability": 0.9,
        "consistency": 0.85,
        "age": 0.75
    }
)
```

### Maintenance Events

#### MemoryExpired
Triggered when a memory reaches its expiration time.

```python
from memorytrust.events import MemoryExpired

event = MemoryExpired(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    expiration_reason="Time-based expiration"
)
```

#### MemoryRepairRequested
Triggered when a repair request is initiated.

```python
from memorytrust.events import MemoryRepairRequested, Priority

event = MemoryRepairRequested(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    repair_request_id=uuid4(),
    memory_id=uuid4(),
    agent_id="agent-001",
    repair_type="VERIFY",
    priority=Priority.HIGH
)
```

#### MemoryRepairCompleted
Triggered when a repair is completed.

```python
from memorytrust.events import MemoryRepairCompleted

event = MemoryRepairCompleted(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    repair_request_id=uuid4(),
    memory_id=uuid4(),
    success=True,
    result={"status": "verified", "confidence": 0.95}
)
```

### Deletion Events

#### MemoryDeletionRequested
Triggered when deletion is requested.

```python
from memorytrust.events import MemoryDeletionRequested

event = MemoryDeletionRequested(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    reason="User requested deletion",
    requested_by="user-123"
)
```

#### MemoryDeletionCompleted
Triggered when deletion is completed.

```python
from memorytrust.events import MemoryDeletionCompleted

event = MemoryDeletionCompleted(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    deleted_from=["database", "cache", "search_index"]
)
```

### Security Events

#### SecurityIncidentDetected
Triggered when security issues are detected.

```python
from memorytrust.events import SecurityIncidentDetected, IncidentType, Severity

event = SecurityIncidentDetected(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    incident_id=uuid4(),
    incident_type=IncidentType.POISONING_ATTEMPT,
    severity=Severity.CRITICAL,
    description="Potential memory poisoning detected",
    affected_memories=[uuid4(), uuid4()]
)
```

## Kafka Topics

Each event type maps to a Kafka topic:

| Event | Topic | Partitions | Retention |
|-------|-------|------------|-----------|
| MemoryCandidateReceived | memory-candidates-received | 3 | 7 days |
| MemoryCreated | memory-created | 3 | 30 days |
| MemoryVerified | memory-verified | 3 | 30 days |
| MemoryConflictDetected | memory-conflicts | 3 | 90 days |
| MemoryQuarantined | memory-quarantined | 3 | 90 days |
| MemoryTrustUpdated | memory-trust-updated | 3 | 30 days |
| MemoryExpired | memory-expired | 2 | 7 days |
| MemoryRepairRequested | memory-repairs-requested | 3 | 90 days |
| MemoryRepairCompleted | memory-repairs-completed | 3 | 90 days |
| MemoryDeletionRequested | memory-deletions-requested | 3 | 7 days |
| MemoryDeletionCompleted | memory-deletions-completed | 3 | 7 days |
| SecurityIncidentDetected | security-incidents | 3 | 1 year |

## Usage Examples

### Python Producer

```python
import json
from kafka import KafkaProducer
from memorytrust.events import MemoryCreated, TrustLevel
from uuid import uuid4
from datetime import datetime

producer = KafkaProducer(
    bootstrap_servers=['localhost:9092'],
    value_serializer=lambda v: json.dumps(v).encode('utf-8')
)

event = MemoryCreated(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    agent_id="agent-001",
    content="Important memory",
    trust_level=TrustLevel.HIGH
)

producer.send('memory-created', event.to_dict())
producer.flush()
```

### Python Consumer

```python
import json
from kafka import KafkaConsumer
from memorytrust.events import MemoryCreated

consumer = KafkaConsumer(
    'memory-created',
    bootstrap_servers=['localhost:9092'],
    value_deserializer=lambda m: json.loads(m.decode('utf-8')),
    group_id='my-consumer-group'
)

for message in consumer:
    event_data = message.value
    event = MemoryCreated(**event_data)
    print(f"Processed: {event.memory_id}")
```

### TypeScript Producer

```typescript
import { Kafka } from 'kafkajs';
import { MemoryCreated, EventType, TrustLevel } from '@memorytrust/event-contracts';
import { v4 as uuidv4 } from 'uuid';

const kafka = new Kafka({
  clientId: 'memorytrust-producer',
  brokers: ['localhost:9092']
});

const producer = kafka.producer();
await producer.connect();

const event: MemoryCreated = {
  eventId: uuidv4(),
  eventType: EventType.MEMORY_CREATED,
  timestamp: new Date().toISOString(),
  memoryId: uuidv4(),
  agentId: 'agent-001',
  content: 'Important memory',
  trustLevel: TrustLevel.HIGH,
  tags: ['tag1', 'tag2']
};

await producer.send({
  topic: 'memory-created',
  messages: [{ value: JSON.stringify(event) }]
});

await producer.disconnect();
```

### TypeScript Consumer

```typescript
import { Kafka } from 'kafkajs';
import { MemoryCreated } from '@memorytrust/event-contracts';

const kafka = new Kafka({
  clientId: 'memorytrust-consumer',
  brokers: ['localhost:9092']
});

const consumer = kafka.consumer({ groupId: 'my-consumer-group' });
await consumer.connect();
await consumer.subscribe({ topic: 'memory-created' });

await consumer.run({
  eachMessage: async ({ topic, partition, message }) => {
    const event: MemoryCreated = JSON.parse(message.value?.toString() || '{}');
    console.log(`Processed: ${event.memoryId}`);
  }
});
```

## Schema Validation

Validate events against JSON Schema:

```python
import jsonschema
import json

# Load schema
with open('schemas/memory-events.json') as f:
    schema = json.load(f)

event_data = {
    "eventId": "550e8400-e29b-41d4-a716-446655440000",
    "eventType": "MemoryCreated",
    "timestamp": "2024-01-15T10:30:00Z",
    "memoryId": "550e8400-e29b-41d4-a716-446655440001",
    "agentId": "agent-001",
    "content": "Memory content",
    "trustLevel": "HIGH"
}

try:
    jsonschema.validate(event_data, schema['definitions']['MemoryCreated'])
    print("Valid event")
except jsonschema.ValidationError as e:
    print(f"Invalid event: {e.message}")
```

## Best Practices

### Idempotency

Events should be idempotent. Use stable event IDs:

```python
import hashlib

def generate_event_id(agent_id, memory_id, event_type):
    combined = f"{agent_id}:{memory_id}:{event_type}"
    return hashlib.sha256(combined.encode()).hexdigest()
```

### Ordering

Kafka preserves order within a partition. Use agent_id as partition key:

```python
producer.send(
    topic='memory-created',
    key=event.agent_id.encode(),  # Ensures order per agent
    value=event.to_dict()
)
```

### Error Handling

Implement dead letter queues for failed processing:

```python
def send_to_dlq(event, error):
    dlq_producer.send(
        topic='memory-events-dlq',
        value={
            'original_event': event.to_dict(),
            'error': str(error),
            'timestamp': datetime.utcnow().isoformat()
        }
    )
```

### Monitoring

Monitor event processing:

```python
metrics = {
    'events_processed': 0,
    'events_failed': 0,
    'processing_latency': []
}

start = time.time()
# Process event
latency = time.time() - start
metrics['processing_latency'].append(latency)
```

## Versioning

Events follow semantic versioning:

```python
# Version 1.0
event = MemoryCreated(
    event_id=uuid4(),
    timestamp=datetime.utcnow(),
    memory_id=uuid4(),
    agent_id="agent-001",
    content="Content",
    trust_level=TrustLevel.HIGH
)
```

Future versions add optional fields without breaking existing consumers.

## Documentation

- **JSON Schema**: `/schemas/memory-events.json`
- **Python Types**: `/events.py`
- **TypeScript Types**: `/events.ts`

## Support

For issues with event contracts:

- Check schema documentation
- Validate events against JSON Schema
- Review example usage in this README
- Check Kafka consumer logs for deserialization errors
