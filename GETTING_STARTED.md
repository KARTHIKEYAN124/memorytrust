# MemoryTrust Getting Started Guide

## Quick Start (5 minutes)

### Prerequisites

- Docker Desktop (Windows/Mac) or Docker Engine (Linux)
- Docker Compose v2.20+
- 8GB RAM minimum (12GB recommended)
- 10GB free disk space

### Start the Full Stack

```bash
cd memorytrust

# Copy environment file
cp .env.example .env

# Start all services
docker compose up -d

# Wait for initialization
sleep 30

# Check status
docker compose ps
```

### Access the Applications

| Service | URL | Credentials |
|---------|-----|-------------|
| **Frontend** | http://localhost:3000 | demo@example.com / demo_password |
| **API** | http://localhost:8080 | (use JWT from login) |
| **API Docs** | http://localhost:8080/swagger-ui.html | - |
| **Prometheus** | http://localhost:9090 | - |
| **Grafana** | http://localhost:3001 | admin / admin |
| **Jaeger** | http://localhost:16686 | - |
| **Kafka UI** | http://localhost:8081 | - |

## First Time Setup

### 1. Initialize Database

```bash
make migrate-dev
```

This runs:
- Flyway migrations
- Schema creation
- Initial constraints and indexes
- pgvector extension setup

### 2. Seed Demo Data

```bash
make seed
```

Creates:
- Demo organization and workspace
- Sample users
- Example memories with relationships
- Conflict scenarios for testing
- Security incident samples

### 3. Verify Services

```bash
make check-health
```

Should output:
```
✅ Frontend OK
✅ API OK
✅ AI Engine OK
```

## Development Workflow

### Run Tests Locally

```bash
# All tests
make test

# Just unit tests
make test-unit

# Just integration tests
make test-integration

# Generate coverage
make coverage
```

### Code Formatting

```bash
# Check formatting
make lint

# Auto-fix
make format

# Type checking
make type-check
```

### View Logs

```bash
# All services
docker compose logs -f

# Specific service
make logs-memory-core
make logs-ai-engine
make logs-web
```

## Common Tasks

### Add a Memory via API

```bash
# Get token
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"demo@example.com","password":"demo_password"}' | jq -r '.accessToken')

# Add memory
curl -X POST http://localhost:8080/api/v1/memories \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "content": "User prefers Python for data science",
    "memoryType": "PREFERENCE",
    "sourceType": "DIRECT_USER_STATEMENT",
    "sensitivity": "PERSONAL"
  }'
```

### Search Memories

```bash
curl -X POST http://localhost:8080/api/v1/memories/search \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "query": "What programming languages does the user prefer?",
    "limit": 10
  }'
```

### View Conflicts

```bash
curl http://localhost:8080/api/v1/conflicts \
  -H "Authorization: Bearer $TOKEN" | jq .
```

### Database Access

```bash
# Connect to PostgreSQL
make shell-postgres

# Example query
SELECT id, content, trust_score FROM memories LIMIT 10;
```

### Redis CLI

```bash
make redis-cli
```

### Kafka Topics

```bash
# List topics
make kafka-topics

# Consume events (replace TOPIC_NAME)
make kafka-consume TOPIC=memory-created
```

## Troubleshooting

### Services won't start

```bash
# Check Docker
docker compose ps

# Check logs
docker compose logs

# Clean up and restart
docker compose down -v
docker compose up -d
```

### Database connection errors

```bash
# Check PostgreSQL is running
docker compose ps | grep postgres

# Connect directly
make shell-postgres

# Verify tables
\dt
```

### Migrations failed

```bash
# Check migration status
docker compose exec memory-core ./gradlew flywayInfo

# Clean and re-run
docker compose exec memory-core ./gradlew flywayClean
docker compose exec memory-core ./gradlew flywayMigrate
```

### Frontend won't load

```bash
# Check build
docker compose logs web

# Rebuild
docker compose down web
docker compose up -d web

# Check dependencies
docker compose exec web npm list
```

### Tests failing

```bash
# Run with verbose output
docker compose exec memory-core ./gradlew test --info

# Check test report
open services/memory-core/build/reports/tests/test/index.html
```

## Development Best Practices

### 1. Code Changes
- Make changes locally in your editor
- Volumes are mounted for hot reload where supported
- Restart services if needed: `docker compose restart web`

### 2. Database Changes
- Create new Flyway migration files for schema changes
- Never modify existing migration files
- Test migrations: `make migrate-dev`

### 3. Testing
- Write tests for new code
- Run tests before committing: `make test`
- Ensure >80% coverage: `make coverage`

### 4. Commits
- Use conventional commits: `feat:`, `fix:`, `test:`, `docs:`, `chore:`
- Example: `git commit -m "feat: add memory contradiction detection"`

### 5. Documentation
- Update README if interface changes
- Document new API endpoints in docs/api/
- Update ADRs if making architectural decisions

## Architecture Overview

```
┌─────────────────────────────────────────┐
│         Frontend (Next.js)              │
│        localhost:3000                   │
└─────────────┬───────────────────────────┘
              │
              │ HTTPS
              ▼
┌─────────────────────────────────────────┐
│      API Gateway / Load Balancer        │
└─────────────┬───────────────────────────┘
              │
      ┌───────┴────────┐
      │                │
      ▼                ▼
┌──────────────┐  ┌──────────────┐
│ Memory Core  │  │  AI Engine   │
│   (Java)     │  │  (Python)    │
│ Port 8080    │  │  Port 8000   │
└──────┬───────┘  └──────┬───────┘
       │                 │
       └────────┬────────┘
                │
       ┌────────┴─────────┐
       │                  │
       ▼                  ▼
   ┌────────────┐    ┌──────────┐
   │PostgreSQL  │    │  Redis   │
   │ + pgvector │    │  Kafka   │
   └────────────┘    └──────────┘
```

## Next Steps

1. **Explore the API**: Visit http://localhost:8080/swagger-ui.html
2. **Try the Dashboard**: Visit http://localhost:3000
3. **Read the Code**: Check `services/memory-core/` and `services/ai-engine/`
4. **Run Tests**: Execute `make test`
5. **Check Docs**: Review `docs/` directory
6. **Submit Issues**: Create GitHub issues for bugs

## Key Resources

- **Architecture**: `docs/architecture/overview.md`
- **API Reference**: `docs/api/endpoints.md`
- **Security Model**: `SECURITY.md`
- **Development Guide**: `CLAUDE.md`
- **Testing Guide**: `docs/development/testing-guide.md`
- **Deployment**: `docs/deployment/`

## Support

- Check `TROUBLESHOOTING.md` for common issues
- Review service logs: `docker compose logs <service>`
- Run health checks: `make check-health`
- Ask for help on GitHub Discussions

## Performance Tips

- Use `make dev` instead of `make docker-up` for better reload
- Run specific tests to avoid full suite: `make test-unit`
- Monitor with Grafana: http://localhost:3001
- Check traces in Jaeger: http://localhost:16686

---

**Happy coding! 🚀**
