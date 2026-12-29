# ADR-003: Kafka for Event Durability

**Date**: 2026-12-29  
**Status**: Accepted  
**Affects**: Event propagation, background job processing, service decoupling

## Context

MemoryTrust must reliably propagate state changes (memory created, updated, deleted) to background services. Events may be:
1. Published to Kafka and immediately forgotten (producer perspective)
2. Consumed asynchronously by repair engine, analytics, search indexers
3. Replayed if consumer crashes (durability requirement)
4. Retained indefinitely for audit trail

Evaluated options:
1. **Synchronous processing** (REST calls) - blocks API
2. **In-memory queue** (SQS-like) - loses events on crash
3. **Kafka** - durable, distributed, replay-capable
4. **Database queue** - simpler but slower
5. **Dedicated MQ** (RabbitMQ) - operational overhead

## Decision

We use **Apache Kafka** for event durability with:
- Topic replication (min 2 replicas, recommended 3)
- Persistence to disk (retention: 7 days or unlimited for audit topics)
- Exactly-once delivery semantics (via idempotent producers)
- Consumer groups for independent consumers
- Offset management for replay capability

## Consequences

### Positive
- **Durability**: Events persisted to disk before returning to producer
- **Replay**: Consumer offset can be reset to replay events
- **Decoupling**: Services don't depend on each other's availability
- **Parallelism**: Multiple consumers can process independently
- **Ordering**: Partition key guarantees ordering within partition
- **Scalability**: Consumers can scale horizontally
- **Stream Processing**: Foundation for real-time analytics
- **Audit Trail**: Immutable log of all events
- **Exactly-Once**: With idempotent configuration

### Negative
- **Operational Complexity**: Another distributed system to manage
- **Latency**: Not suitable for strictly synchronous operations
- **Network Overhead**: Events travel to Kafka and back
- **Storage**: Retention policies can consume significant disk
- **Learning Curve**: Developers must understand partitions, offsets, groups
- **Debugging**: Offset lag issues harder to diagnose

### Mitigation

**Complexity**:
- Automated Kafka setup via Docker Compose
- Clear runbooks for common issues
- Monitoring for lag and consumer health
- Alert on partition rebalancing

**Latency**:
- Used only for async operations
- Synchronous operations still use direct database writes
- API response doesn't wait for event processing

**Storage**:
- Short retention (7 days) for volatile topics
- Long retention (unlimited) for audit topics only
- Tiered storage if needed

## Implementation Details

### Topics

```yaml
topics:
  memory_events:
    partitions: 10                    # For parallelism
    replication_factor: 2             # Durability
    retention_ms: 604800000           # 7 days
    cleanup_policy: delete
    compression_type: snappy
  
  conflict_events:
    partitions: 5
    replication_factor: 2
    retention_ms: 2592000000          # 30 days
    cleanup_policy: delete
  
  audit_events:
    partitions: 1                     # Ordered audit trail
    replication_factor: 3             # High durability
    retention_ms: -1                  # Unlimited
    cleanup_policy: delete
  
  repair_jobs:
    partitions: 10
    replication_factor: 2
    retention_ms: 86400000            # 1 day
    cleanup_policy: delete
```

### Event Schema

```json
{
  "event_type": "MEMORY_CREATED",
  "event_id": "evt_12345678",
  "timestamp": "2026-12-29T14:30:00Z",
  "version": 1,
  "workspace_id": 100,
  "user_id": 456,
  "agent_id": "agent_xyz",
  "memory_id": 789,
  "data": {
    "content": "User prefers async/await",
    "category": "PREFERENCE",
    "trust_level": "UNVERIFIED",
    "source_type": "DIRECT_USER_STATEMENT"
  },
  "correlation_id": "corr_abc123"
}
```

### Producer Configuration (Memory Core Service)

```java
@Configuration
public class KafkaProducerConfig {
    
    @Bean
    public ProducerFactory<String, MemoryEvent> producerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "kafka:9092");
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, 
            StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, 
            JsonSerializer.class);
        
        // Exactly-once semantics
        configProps.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        configProps.put(ProducerConfig.ACKS_CONFIG, "all");
        configProps.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        configProps.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        
        // Compression
        configProps.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        
        return new DefaultKafkaProducerFactory<>(configProps);
    }
    
    @Bean
    public KafkaTemplate<String, MemoryEvent> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }
}
```

### Event Publishing

```java
@Service
public class MemoryEventPublisher {
    
    @Autowired
    private KafkaTemplate<String, MemoryEvent> kafkaTemplate;
    
    public void publishMemoryCreated(Memory memory) {
        MemoryEvent event = new MemoryEvent(
            EventType.MEMORY_CREATED,
            memory.getId(),
            memory.getWorkspace().getId(),
            memory.getContent(),
            System.currentTimeMillis()
        );
        
        kafkaTemplate.send("memory_events", 
            String.valueOf(memory.getWorkspaceId()), 
            event);
    }
    
    public void publishMemoryUpdated(Memory memory, String reason) {
        MemoryEvent event = new MemoryEvent(
            EventType.MEMORY_UPDATED,
            memory.getId(),
            memory.getWorkspace().getId(),
            reason,
            System.currentTimeMillis()
        );
        
        kafkaTemplate.send("memory_events", 
            String.valueOf(memory.getWorkspaceId()), 
            event);
    }
    
    public void publishConflictDetected(Long memoryIdA, Long memoryIdB) {
        ConflictEvent event = new ConflictEvent(
            EventType.CONFLICT_DETECTED,
            memoryIdA,
            memoryIdB,
            System.currentTimeMillis()
        );
        
        kafkaTemplate.send("conflict_events", 
            String.format("%d_%d", memoryIdA, memoryIdB), 
            event);
    }
}
```

### Consumer Configuration (Memory Worker Service)

```java
@Configuration
public class KafkaConsumerConfig {
    
    @Bean
    public ConsumerFactory<String, MemoryEvent> consumerFactory() {
        Map<String, Object> props = new HashMap<>();
        
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "kafka:9092");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "memory-repair-group");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, 
            StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, 
            JsonDeserializer.class);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        
        // Exactly-once semantics
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        props.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
        
        // Performance
        props.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, 1024);
        props.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, 500);
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100);
        
        return new DefaultKafkaConsumerFactory<>(props, 
            new StringDeserializer(), 
            new JsonDeserializer<>(MemoryEvent.class));
    }
    
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, MemoryEvent> 
        kafkaListenerContainerFactory() {
        
        ConcurrentKafkaListenerContainerFactory<String, MemoryEvent> factory =
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setCommonErrorHandler(new DefaultErrorHandler());
        factory.setConcurrency(3);  // 3 threads per partition
        factory.getContainerProperties()
            .setAckMode(ContainerProperties.AckMode.MANUAL);
        
        return factory;
    }
}
```

### Event Consumption

```java
@Component
public class MemoryEventListener {
    
    @Autowired
    private RepairEngine repairEngine;
    
    @KafkaListener(topics = "memory_events", groupId = "repair-group")
    public void onMemoryEvent(MemoryEvent event, Acknowledgment ack) {
        try {
            switch (event.getEventType()) {
                case MEMORY_CREATED:
                    handleMemoryCreated(event);
                    break;
                case MEMORY_UPDATED:
                    handleMemoryUpdated(event);
                    break;
                case CONFLICT_DETECTED:
                    handleConflictDetected(event);
                    break;
                default:
                    log.warn("Unknown event type: {}", event.getEventType());
            }
            
            // Manual commit on success
            ack.acknowledge();
            
        } catch (Exception e) {
            log.error("Error processing event: {}", event, e);
            // Nack will trigger retry
            throw e;
        }
    }
    
    private void handleMemoryCreated(MemoryEvent event) {
        // Run initial trust assessment
        repairEngine.assessNewMemory(event.getMemoryId());
    }
    
    private void handleMemoryUpdated(MemoryEvent event) {
        // Check for contradictions
        repairEngine.detectContradictions(event.getMemoryId());
    }
}
```

## Partition Strategy

Memory events are partitioned by workspace_id:

```
partition_key = workspace_id % num_partitions
```

**Benefits**:
- All memories for same workspace in same partition
- Ordering preserved per workspace
- Load distributed across partitions
- Scaling independent per workspace

## Failure Handling

### Producer Failures
- Retries with exponential backoff
- If Kafka unavailable, database transaction still succeeds
- Background job periodically checks for unpublished events
- Event published on retry

### Consumer Failures
- Failed message remains in partition at current offset
- Consumer group stays at that offset
- Automatic retry after backoff
- If repeated failures, manual intervention or dead-letter topic

### Offset Management
```java
// Consumer tracks offset automatically
// To replay from specific point:
props.put("auto.offset.reset", "earliest");  // Start from beginning

// In production, track offset explicitly:
consumer.seek(partition, specificOffset);
```

## Monitoring

```yaml
alerts:
  consumer_lag:
    threshold: 10000 messages
    action: page on-call
  
  consumer_lag_time:
    threshold: 5 minutes
    action: page on-call
  
  partition_rebalance:
    threshold: > 1 per hour
    action: investigate
  
  broker_unavailable:
    threshold: immediately
    action: critical alert
```

## References

- Apache Kafka Documentation: https://kafka.apache.org/documentation/
- Kafka Exactly-Once Semantics: https://kafka.apache.org/documentation/#semantics
- Spring Kafka: https://spring.io/projects/spring-kafka

## Related ADRs

- ADR-001: PostgreSQL as source of truth
- ADR-005: Multi-tenancy approach
