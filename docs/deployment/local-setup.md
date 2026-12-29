# MemoryTrust Local Development Setup

## Prerequisites

- **Docker & Docker Compose** (Docker Desktop 4.0+)
- **Git** (for cloning repository)
- **Node.js** 18+ (for frontend local development)
- **Java 21+** (for backend local development without Docker)
- **Python 3.11+** (for AI engine local development without Docker)
- **Make** or **bash** (for running commands)

**System Requirements**:
- **Disk**: 10GB free space for Docker images and data
- **RAM**: 8GB minimum (16GB recommended)
- **CPU**: 4 cores minimum (8 cores recommended)

## Quick Start

```bash
# 1. Clone repository
git clone https://github.com/yourgithub/memorytrust.git
cd memorytrust

# 2. Setup environment
cp .env.example .env

# 3. Start all services
docker compose up -d

# 4. Wait for services to be ready
sleep 15

# 5. Run database migrations
docker compose exec memory-core ./gradlew flywayMigrate

# 6. Create test data (optional)
docker compose exec postgres psql -U memorytrust -d memorytrust \
  -f /docker-entrypoint-initdb.d/seed-data.sql

# 7. Access services
# Frontend: http://localhost:3000
# API: http://localhost:8080
# Postgres: localhost:5432 (user: memorytrust, password: memorytrust_dev)
# Redis: localhost:6379
# Kafka: localhost:9092

# 8. Login
# Email: demo@example.com
# Password: demo_password
```

## Service Architecture

### Core Services

```
┌─────────────────────────────────────────────────────────┐
│ Docker Compose Services                                 │
│                                                         │
│ postgres (pgvector)      - PostgreSQL 16                │
│ redis                    - Redis 7                      │
│ zookeeper                - Kafka coordination           │
│ kafka                    - Apache Kafka                 │
│ memory-core              - Spring Boot Java backend     │
│ ai-engine                - FastAPI Python backend       │
│ memory-worker            - Background job processor     │
│ web                      - Next.js frontend             │
│ prometheus               - Metrics collection           │
│ grafana                  - Dashboards                   │
│ jaeger                   - Distributed tracing          │
│ minio                    - S3-compatible object storage │
│                                                         │
└─────────────────────────────────────────────────────────┘
```

## Service Verification

### Check Service Status

```bash
# List all running containers
docker compose ps

# Expected output:
# NAME            STATUS          PORTS
# memorytrust-postgres     Up          5432/tcp
# memorytrust-redis        Up          6379/tcp
# memorytrust-kafka        Up          9092/tcp
# memorytrust-memory-core  Up          8080/tcp
# memorytrust-ai-engine    Up          8081/tcp
# memorytrust-web          Up          3000/tcp
```

### Health Checks

```bash
# API Health
curl http://localhost:8080/health
# Expected: {"status":"UP"...}

# Frontend Health
curl http://localhost:3000
# Expected: HTML page loads

# AI Engine Health
curl http://localhost:8081/health
# Expected: {"status":"ok"}

# Database Connection
docker compose exec postgres pg_isready -U memorytrust
# Expected: accepting connections

# Redis Connection
docker compose exec redis redis-cli ping
# Expected: PONG

# Kafka Connection
docker compose exec kafka kafka-broker-api-versions.sh \
  --bootstrap-server localhost:9092
# Expected: list of API versions
```

## Database Setup

### Run Migrations

```bash
# Using Flyway (Spring Boot)
docker compose exec memory-core ./gradlew flywayMigrate

# Or using docker compose service
docker compose exec postgres /docker-entrypoint-initdb.d/init.sh
```

### Access Database

```bash
# Interactive PostgreSQL shell
docker compose exec postgres psql -U memorytrust -d memorytrust

# Common queries
postgres# \dt                 # List tables
postgres# SELECT * FROM memories LIMIT 1;
postgres# SELECT * FROM audit_events ORDER BY created_at DESC LIMIT 10;
postgres# \q                 # Exit
```

### Seed Test Data

```bash
# Insert sample memories
docker compose exec postgres psql -U memorytrust -d memorytrust << 'EOF'
INSERT INTO workspaces (organization_id, name) VALUES (1, 'Test Workspace');
INSERT INTO memories (workspace_id, agent_id, content, status, trust_level, trust_score)
VALUES (1, 'agent_test', 'User prefers Python', 'ACTIVE', 'HIGH', 0.75);
EOF

# Verify
docker compose exec postgres psql -U memorytrust -d memorytrust \
  -c "SELECT id, content, status, trust_score FROM memories;"
```

## Frontend Setup

### Development Mode

```bash
# Install dependencies
cd apps/web
npm install

# Start development server (with hot reload)
npm run dev

# Access at http://localhost:3000
```

### Environment Variables

Create `apps/web/.env.local`:

```bash
NEXT_PUBLIC_API_URL=http://localhost:8080
NEXT_PUBLIC_API_VERSION=v1
NEXT_PUBLIC_ANALYTICS=false
```

## Backend Setup

### Java Backend (memory-core)

```bash
# Build
docker compose exec memory-core ./gradlew build

# Run tests
docker compose exec memory-core ./gradlew test

# Run specific test
docker compose exec memory-core ./gradlew test --tests "*MemoryServiceTest"

# View logs
docker compose logs -f memory-core

# Run migrations
docker compose exec memory-core ./gradlew flywayMigrate
```

### Python Backend (ai-engine)

```bash
# Install dependencies (optional for local dev)
cd services/ai-engine
pip install -r requirements.txt

# Run tests
docker compose exec ai-engine pytest

# View logs
docker compose logs -f ai-engine

# Interactive shell
docker compose exec ai-engine python
```

## Troubleshooting

### Services won't start

```bash
# Check Docker daemon
docker version

# View detailed logs
docker compose logs

# Clean up and restart
docker compose down -v
docker compose up -d
sleep 10
docker compose logs

# Check resource limits
docker stats
# Kill memory-hungry processes if needed
```

### Database connection errors

```bash
# Check PostgreSQL is running
docker compose ps | grep postgres

# Check port availability
lsof -i :5432

# Reinitialize database
docker compose down -v
docker volume rm memorytrust_postgres_data
docker compose up -d postgres
sleep 10
docker compose exec postgres pg_isready
```

### Kafka consumer lag

```bash
# List consumer groups
docker compose exec kafka kafka-consumer-groups.sh \
  --bootstrap-server kafka:9092 --list

# Describe group
docker compose exec kafka kafka-consumer-groups.sh \
  --bootstrap-server kafka:9092 \
  --group memory-repair-group \
  --describe

# Reset offset (if consumer stuck)
docker compose exec kafka kafka-consumer-groups.sh \
  --bootstrap-server kafka:9092 \
  --group memory-repair-group \
  --reset-offsets \
  --to-latest \
  --execute
```

### High memory usage

```bash
# Check container memory
docker stats

# Increase limits in docker-compose.yaml
# memory: 1024m  → memory: 2048m

# Or disable memory limit
# Remove `mem_limit` from service definition

# Restart
docker compose restart
```

### Port conflicts

```bash
# Find process using port
lsof -i :3000      # Frontend
lsof -i :8080      # API
lsof -i :5432      # Postgres
lsof -i :6379      # Redis
lsof -i :9092      # Kafka

# Kill process
kill -9 <PID>

# Or change port in docker-compose.yaml
# "3000:3000" → "3001:3000"
# Then: docker compose up -d
```

### API returns 401 Unauthorized

```bash
# 1. Check if authentication service running
docker compose logs auth-service

# 2. Test login endpoint
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "demo@example.com", "password": "demo_password"}'

# 3. If fails, reinitialize auth
docker compose restart memory-core

# 4. Check JWT secret is set
docker compose exec memory-core env | grep JWT
```

### Search not working

```bash
# Check if embeddings are generated
docker compose exec postgres psql -U memorytrust -d memorytrust \
  -c "SELECT id, embedding FROM memories LIMIT 1;"

# If NULL, trigger embedding generation manually
# Or query without vector search (keyword only)

# Check AI engine is healthy
curl http://localhost:8081/health

# If not, restart
docker compose restart ai-engine
sleep 5
```

## Development Workflow

### Making Code Changes

**Backend (Java)**:
```bash
# Edit source in services/memory-core/src/
# Docker compose automatically rebuilds on startup
# Or manual rebuild:
docker compose down
docker compose up -d memory-core
```

**Frontend (Next.js)**:
```bash
# Edit source in apps/web/
# Hot reload works automatically with `npm run dev`
# Or docker compose:
docker compose restart web
```

**Database Schema**:
```bash
# Add new migration in services/memory-core/src/main/resources/db/migration/
# Name: V{N}__{description}.sql
# Example: V2__add_memory_tags.sql

# Run migration
docker compose exec memory-core ./gradlew flywayMigrate
```

### Testing

```bash
# Run all tests
docker compose exec memory-core ./gradlew test
docker compose exec ai-engine pytest

# Run tests in watch mode
docker compose exec memory-core ./gradlew test --continuous

# Generate coverage report
docker compose exec memory-core ./gradlew jacocoTestReport
# View: services/memory-core/build/reports/jacoco/test/html/index.html
```

### Debugging

**Java Backend**:
```bash
# Add debug configuration
# In memory-core service, add:
# JAVA_TOOL_OPTIONS: "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=5005"

docker compose restart memory-core

# In IDE (IntelliJ/VS Code):
# Run → Edit Configurations → Add "Remote"
# Host: localhost, Port: 5005
# Click Debug
```

**Python Backend**:
```bash
# Add breakpoint
import pdb; pdb.set_trace()

# Or use interactive shell
docker compose exec ai-engine python -i <script.py>
```

**Frontend**:
```bash
# Browser DevTools (F12)
# VS Code Debugger:
# Run → Add Configuration → "Chrome"
# Then attach to http://localhost:3000
```

## Performance Optimization

### Increase Resource Limits

Edit `docker-compose.yaml`:

```yaml
memory-core:
  services:
    - memory-core
  deploy:
    resources:
      limits:
        memory: 2G
        cpus: '2'
      reservations:
        memory: 1G
        cpus: '1'
```

Then restart:
```bash
docker compose down
docker compose up -d
```

### Database Optimization

```bash
# Analyze query performance
docker compose exec postgres psql -U memorytrust -d memorytrust << 'EOF'
EXPLAIN ANALYZE SELECT * FROM memories WHERE status = 'ACTIVE';
EOF

# Create missing indexes
docker compose exec postgres psql -U memorytrust -d memorytrust \
  -f services/memory-core/src/main/resources/db/init/indexes.sql
```

### Caching Optimization

```bash
# Monitor Redis
docker compose exec redis redis-cli INFO memory

# Clear cache (useful during development)
docker compose exec redis redis-cli FLUSHDB

# Monitor hit rate
docker compose exec redis redis-cli INFO stats
```

## Common Tasks

### Reset to Clean State

```bash
# Remove all data
docker compose down -v

# Start fresh
docker compose up -d
sleep 15
docker compose exec memory-core ./gradlew flywayMigrate
```

### View Logs

```bash
# All services
docker compose logs

# Specific service
docker compose logs memory-core

# Follow logs (tail -f)
docker compose logs -f memory-core

# Last 100 lines
docker compose logs --tail=100 memory-core
```

### Database Backup

```bash
# Create backup
docker compose exec postgres pg_dump -U memorytrust memorytrust \
  > backup_$(date +%Y%m%d_%H%M%S).sql

# Restore backup
docker compose exec -T postgres psql -U memorytrust memorytrust \
  < backup_20261229_143000.sql
```

## References

- [Docker Compose Documentation](https://docs.docker.com/compose/)
- [PostgreSQL Documentation](https://www.postgresql.org/docs/)
- [Spring Boot Documentation](https://spring.io/projects/spring-boot)
- [FastAPI Documentation](https://fastapi.tiangolo.com/)
- [Next.js Documentation](https://nextjs.org/docs)

## Next Steps

1. **Start local server**: `docker compose up -d`
2. **Run migrations**: `docker compose exec memory-core ./gradlew flywayMigrate`
3. **Access dashboard**: http://localhost:3000
4. **Read API docs**: See `docs/api/endpoints.md`
5. **Make first API call**: See `README.md` for examples
