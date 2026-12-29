# MemoryTrust Memory Core Service

A production-ready Spring Boot backend service for MemoryTrust's memory ingestion, retrieval, security, and provenance tracking.

## Features

- **Memory Ingestion**: Secure memory ingestion with validation and versioning
- **Memory Retrieval**: Fast retrieval with semantic search and filtering
- **Security**: Memory quarantine, incident tracking, and security assessments
- **Provenance**: Complete audit trail and versioning of all memory changes
- **Vector Search**: PostgreSQL pgvector integration for semantic similarity
- **Caching**: Redis-backed caching for performance optimization
- **Event Streaming**: Kafka integration for async event processing
- **Observability**: OpenTelemetry integration for distributed tracing

## Technology Stack

- Java 21+
- Spring Boot 3.3
- PostgreSQL with pgvector
- Redis
- Apache Kafka
- OpenTelemetry

## Getting Started

### Prerequisites

- JDK 21+
- Maven 3.9+
- Docker and Docker Compose

### Local Development

1. Start infrastructure services:

```bash
docker-compose up -d
```

2. Build the project:

```bash
mvn clean install
```

3. Run the application:

```bash
mvn spring-boot:run
```

The service will start on `http://localhost:8081/api`

### Health Checks

```bash
# Overall health
curl http://localhost:8081/api/v1/health

# Readiness probe
curl http://localhost:8081/api/v1/health/ready

# Liveness probe
curl http://localhost:8081/api/v1/health/live
```

## API Endpoints

### Memory Management

- `POST /v1/memories` - Create new memory
- `GET /v1/memories/{memoryId}` - Retrieve memory by ID
- `GET /v1/memories/external/{externalId}` - Retrieve memory by external ID
- `GET /v1/memories/workspace/{workspaceId}` - List workspace memories
- `PUT /v1/memories/{memoryId}` - Update memory
- `DELETE /v1/memories/{memoryId}` - Delete memory
- `POST /v1/memories/{memoryId}/validate` - Validate memory

### Security

- `POST /v1/security/incidents` - Report security incident
- `GET /v1/security/workspace/{workspaceId}/incidents` - List incidents
- `GET /v1/security/incidents/{incidentId}` - Get incident details
- `POST /v1/security/incidents/{incidentId}/resolve` - Resolve incident
- `POST /v1/security/quarantine/memory/{memoryId}` - Quarantine memory

### Provenance

- `GET /v1/provenance/memory/{memoryId}/history` - Get memory history
- `GET /v1/provenance/workspace/{workspaceId}/events` - Get provenance events
- `GET /v1/provenance/workspace/{workspaceId}/audit-trail` - Get audit trail

## Database Schema

The service uses Flyway for schema migrations. Migrations are located in `src/main/resources/db/migration/`.

Key tables:
- `users` - User accounts
- `organizations` - Organizations
- `workspaces` - Workspaces within organizations
- `memories` - Memory records
- `memory_versions` - Memory version history
- `memory_trust_assessments` - Trust assessments
- `security_incidents` - Security incident reports
- `provenance_events` - Provenance audit trail

## Configuration

### Environment Variables

- `SPRING_DATASOURCE_URL` - PostgreSQL connection string
- `SPRING_DATASOURCE_USERNAME` - Database username
- `SPRING_DATASOURCE_PASSWORD` - Database password
- `SPRING_REDIS_HOST` - Redis host
- `SPRING_REDIS_PORT` - Redis port
- `SPRING_KAFKA_BOOTSTRAP_SERVERS` - Kafka bootstrap servers

### Application Properties

See `src/main/resources/application.properties` for all configuration options.

## Testing

Run all tests:

```bash
mvn test
```

Run integration tests:

```bash
mvn verify
```

Run with coverage:

```bash
mvn clean test jacoco:report
```

## Docker

Build and run the Docker image:

```bash
# Build
docker build -t memorytrust/memory-core:latest .

# Run
docker run -p 8081:8081 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/memorytrust_core \
  -e SPRING_DATASOURCE_USERNAME=postgres \
  -e SPRING_DATASOURCE_PASSWORD=postgres \
  -e SPRING_REDIS_HOST=redis \
  -e SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
  memorytrust/memory-core:latest
```

## Kafka Topics

The service uses the following Kafka topics:

- `memory-ingestion-events` - Memory ingestion events (retention: 7 days)
- `memory-retrieval-events` - Memory retrieval events (retention: 3 days)
- `security-incident-events` - Security incident events (retention: 30 days)
- `provenance-events` - Provenance audit events (retention: 1 year)

## Performance Considerations

- Vector search queries use pgvector with indexing for fast similarity searches
- Redis caching reduces database load for frequently accessed memories
- Kafka async processing prevents blocking on event publishing
- Database connection pooling (Hikari) ensures efficient connection management
- Batch operations reduce transaction overhead

## Security

- All memory access is validated against workspace authorization
- Sensitive information is never logged or exposed in error messages
- Database credentials must be provided via environment variables
- Cross-Origin Resource Sharing (CORS) is configured for frontend access
- Security incidents are automatically tracked and reported

## Monitoring

The service exposes metrics via:

- Prometheus metrics at `/api/actuator/metrics`
- Health status at `/api/actuator/health`
- OpenTelemetry tracing to configured Jaeger endpoint

## Troubleshooting

### Connection to PostgreSQL fails
Ensure PostgreSQL is running and accessible at the configured URL.

### Kafka connection errors
Check that Kafka bootstrap servers are reachable and in the correct format.

### High database latency
Check vector search performance and ensure indexes are created on embedding column.

## Contributing

1. Create a feature branch
2. Implement changes with tests
3. Run full test suite
4. Submit pull request with descriptions

## License

Proprietary - MemoryTrust Project
