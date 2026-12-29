# MemoryTrust Memory Core - Quick Start Guide

## Prerequisites

- Java 21 JDK
- Maven 3.9+
- Docker and Docker Compose
- Git

## 1. Start Infrastructure (5 minutes)

```bash
# Start PostgreSQL, Redis, and Kafka
docker-compose up -d

# Verify services are running
docker-compose ps

# Wait for health checks
sleep 10
```

## 2. Build the Project (3 minutes)

```bash
# Navigate to memory-core directory
cd services/memory-core

# Build with Maven
mvn clean install

# Or skip tests for faster build
mvn clean install -DskipTests
```

## 3. Run the Service (2 minutes)

```bash
# Option 1: Using Maven
mvn spring-boot:run

# Option 2: Using Java directly
java -jar target/memory-core-1.0.0-SNAPSHOT.jar

# Option 3: Using Docker
docker build -t memorytrust/memory-core:latest .
docker run -p 8081:8081 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/memorytrust_core \
  -e SPRING_DATASOURCE_USERNAME=postgres \
  -e SPRING_DATASOURCE_PASSWORD=postgres \
  -e SPRING_REDIS_HOST=redis \
  -e SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
  memorytrust/memory-core:latest
```

## 4. Verify Service is Running

```bash
# Check health
curl http://localhost:8081/api/v1/health

# Expected response:
# {"status":"UP","service":"memory-core-service","version":"1.0.0"}
```

## 5. Test Basic API

### Create an Organization

```bash
# Note: First create an organization
curl -X POST http://localhost:8081/api/v1/organizations \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Test Org",
    "slug": "test-org"
  }'
```

### Create a Workspace

```bash
curl -X POST http://localhost:8081/api/v1/workspaces \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Test Workspace",
    "slug": "test-ws",
    "organizationId": 1
  }'
```

### Create a Memory

```bash
curl -X POST http://localhost:8081/api/v1/memories \
  -H "Content-Type: application/json" \
  -d '{
    "externalId": "mem-001",
    "workspaceId": 1,
    "agentId": "agent-001",
    "content": "This is test memory content",
    "summary": "Test memory",
    "category": "GENERAL",
    "tags": ["test", "demo"],
    "metadata": {
      "source": "api",
      "importance": "high"
    }
  }'
```

### Retrieve a Memory

```bash
curl http://localhost:8081/api/v1/memories/1?workspaceId=1
```

### Get Workspace Memories

```bash
curl http://localhost:8081/api/v1/memories/workspace/1?page=0&size=10
```

### Report a Security Incident

```bash
curl -X POST http://localhost:8081/api/v1/security/incidents \
  -H "Content-Type: application/json" \
  -d '{
    "workspaceId": 1,
    "type": "DATA_POISONING",
    "severity": "HIGH",
    "description": "Suspicious memory detected",
    "evidence": "Content analysis detected anomaly",
    "detectedBy": "system"
  }'
```

### View Audit Trail

```bash
curl http://localhost:8081/api/v1/provenance/memory/1/history
```

## 6. Run Tests

```bash
# Unit tests only
mvn test

# Integration tests
mvn verify

# With coverage
mvn clean test jacoco:report
# View coverage at: target/site/jacoco/index.html
```

## 7. Common Endpoints Reference

| Method | Endpoint | Purpose |
|--------|----------|---------|
| POST | /v1/memories | Create memory |
| GET | /v1/memories/{id} | Get memory |
| PUT | /v1/memories/{id} | Update memory |
| GET | /v1/memories/workspace/{wsId} | List memories |
| GET | /v1/security/workspace/{wsId}/incidents | List incidents |
| POST | /v1/security/incidents | Report incident |
| GET | /v1/provenance/memory/{id}/history | Audit trail |
| GET | /v1/health | Health check |

## 8. Troubleshooting

### Service won't start

```bash
# Check logs
docker-compose logs -f postgres kafka redis

# Restart services
docker-compose restart

# Rebuild everything
docker-compose down -v
docker-compose up -d
```

### Database connection refused

```bash
# Check PostgreSQL is running
docker-compose ps postgres

# Check if database exists
docker-compose exec postgres psql -U postgres -l

# View PostgreSQL logs
docker-compose logs postgres
```

### Port conflicts

```bash
# If 8081 is in use, change in application.properties
server.port=8082

# If Kafka port 9092 is in use, update bootstrap servers
spring.kafka.bootstrap-servers=localhost:9093
```

### Out of memory

```bash
# Increase Java heap
export JAVA_OPTS="-Xms1G -Xmx2G"
mvn spring-boot:run
```

## 9. Development Workflow

```bash
# 1. Make changes to code
# 2. Rebuild
mvn clean install -DskipTests

# 3. Restart service
# (Ctrl+C to stop, then run again)
mvn spring-boot:run

# 4. Test your changes
curl http://localhost:8081/api/v1/health

# 5. Run full test suite before committing
mvn clean verify
```

## 10. Database Commands

```bash
# Connect to PostgreSQL
docker-compose exec postgres psql -U postgres -d memorytrust_core

# Common SQL queries inside psql
\dt                    # List tables
\d memories            # Describe table
SELECT COUNT(*) FROM memories;  # Count records

# Check indexes
SELECT * FROM pg_indexes WHERE tablename = 'memories';

# View schema
\dn+
```

## 11. Redis Commands

```bash
# Connect to Redis
docker-compose exec redis redis-cli

# Check keys
KEYS *

# Monitor activity
MONITOR

# Clear cache
FLUSHDB
```

## 12. Kafka Commands

```bash
# List topics
docker-compose exec kafka kafka-topics.sh \
  --bootstrap-server localhost:9092 --list

# View topic details
docker-compose exec kafka kafka-topics.sh \
  --bootstrap-server localhost:9092 --describe --topic memory-ingestion-events

# Consume messages
docker-compose exec kafka kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 \
  --topic memory-ingestion-events \
  --from-beginning
```

## 13. Next Steps

1. Read [README.md](README.md) for complete documentation
2. Check [IMPLEMENTATION_SUMMARY.md](IMPLEMENTATION_SUMMARY.md) for architecture details
3. Review API documentation in controllers
4. Explore database schema in `src/main/resources/db/migration/`

## 14. Support

For issues or questions:
1. Check logs: `docker-compose logs -f memory-core`
2. Review configuration: `src/main/resources/application.properties`
3. Inspect database: `docker-compose exec postgres psql`
4. Check Kafka topics for events

Happy coding!
