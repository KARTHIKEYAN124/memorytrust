# MemoryTrust Development Guide

## Project Overview

MemoryTrust is a secure, self-repairing AI memory infrastructure designed to address memory poisoning, contradictions, hallucinations, and unauthorized access in long-horizon AI agents.

**Research Thesis:** Provenance-Aware, Temporally Consistent and Self-Repairing Memory Governance for Long-Horizon Large Language Model Agents

## Technology Stack

- **Frontend:** Next.js 14+, React, TypeScript, Tailwind CSS, shadcn/ui
- **Backend (Core):** Java 21+, Spring Boot 3.x
- **Backend (AI):** Python 3.11+, FastAPI
- **Database:** PostgreSQL with pgvector
- **Cache:** Redis
- **Messaging:** Apache Kafka
- **Graph:** Neo4j or PostgreSQL-based
- **Embeddings:** Sentence Transformers
- **Containerization:** Docker, Docker Compose
- **Infrastructure:** Terraform/OpenTofu, AWS or VPS
- **CI/CD:** GitHub Actions
- **Monitoring:** OpenTelemetry, Prometheus, Grafana

## Development Workflow

### Local Setup

```bash
# Clone and setup
git clone https://github.com/[org]/memorytrust.git
cd memorytrust

# Copy environment
cp .env.example .env

# Start development environment
docker compose -f compose.yaml up -d

# Wait for services to be ready
sleep 10

# Run migrations
make migrate

# Start services
make dev
```

### Code Organization

- `apps/web/` — Next.js frontend
- `services/memory-core/` — Spring Boot Java backend
- `services/ai-engine/` — FastAPI Python backend
- `services/memory-worker/` — Background job processor
- `packages/` — Shared SDKs and contracts
- `infrastructure/` — Docker, Terraform, CI/CD
- `research/` — Datasets, benchmarks, experiments
- `tests/` — Integration, security, performance tests
- `docs/` — Architecture, API, security documentation

## Key Principles

1. **Security First** — Memory is sensitive. All access requires authentication and authorization checks.
2. **Provenance Matters** — Every memory must retain verifiable source information.
3. **Temporal Validity** — Time-dependent information must be explicitly managed.
4. **Contradiction is Normal** — Legitimate updates and actual poisoning must be distinguished.
5. **Durable State** — PostgreSQL is the source of truth. Redis and cache are projections only.
6. **Repair Over Deletion** — Attempt to restore truth before destructively removing data.
7. **Auditability** — All operations must be traceable and reversible where possible.
8. **Research Integrity** — Results must be honest. No fabricated metrics or selective reporting.

## Memory Lifecycle

```
CANDIDATE → VALIDATING → REJECTED
                     ↓
                   ACTIVE → CONTESTED
                     ↓        ↓
                  SUPERSEDED EXPIRED
                     ↓
                  REPAIR_PENDING
                     ↓
                  DELETION_PENDING → DELETED
```

## Development Standards

### Code Quality

- Write complete implementations, not placeholders
- Use meaningful names; avoid abbreviations
- Keep functions focused and pure where possible
- Write tests alongside implementation
- Maintain >80% code coverage
- Use strong typing in TypeScript and Java
- Apply least-privilege principle

### Commits

Follow conventional commits:

```
feat: add memory contradiction detection
fix: prevent cross-tenant memory leakage
docs: update API documentation
test: add integration tests for repair workflow
chore: update dependencies
```

### Database

- Use Flyway for migrations (Java schema)
- Use Alembic for migrations (Python schema)
- Migrations are immutable; create new ones for changes
- Always test migrations with real data volumes
- Include rollback procedures

### Testing

- Unit tests for all business logic
- Integration tests with Testcontainers
- Security tests for authorization and isolation
- E2E tests for user workflows
- Performance baselines for critical paths

```bash
make test              # Run all tests
make test-unit        # Unit tests only
make test-integration # Integration tests
make test-security    # Security tests
make test-e2e         # End-to-end tests
```

### Deployment

- Always run migrations before deployment
- Verify health checks pass
- Run smoke tests
- Monitor error rates for 5 minutes
- Have rollback plan ready

## Research Standards

- Literature review before implementation
- Hypothesis clearly stated
- Experiments reproducible with published configs
- Results reported honestly (including failures)
- Comparisons fair (same models, budget, datasets)
- Limitations documented
- Code and data available for review

## Security Considerations

### Memory Ingestion

- Validate all input before storage
- Detect sensitive information (PII, credentials, secrets)
- Screen for prompt injection
- Check for suspicious patterns
- Apply rate limiting per user/agent

### Memory Retrieval

- Verify user authorization
- Apply temporal filters
- Filter expired/quarantined memories
- Log all accesses
- Monitor for suspicious patterns

### Deletion

- Restrict retrieval immediately
- Process deletion asynchronously
- Verify deletion across all storage systems
- Maintain minimal audit evidence
- Address backup retention explicitly

## Troubleshooting

### Services won't start
```bash
docker compose logs
docker compose ps
```

### Database connection issues
```bash
docker compose exec postgres psql -U memorytrust -d memorytrust
```

### Kafka not consuming events
Check consumer groups:
```bash
docker compose exec kafka kafka-consumer-groups.sh --bootstrap-server kafka:9092 --list
```

### Performance degradation
Check indexes:
```sql
SELECT * FROM pg_stat_user_indexes WHERE idx_scan < 100;
```

## Contributing

1. Create feature branch from `main`
2. Implement with tests
3. Update documentation
4. Submit pull request
5. Ensure CI passes
6. Code review and merge
7. Deploy to staging
8. Verify in staging
9. Merge to production branch
10. Automated production deployment

## Support

- Architecture decisions: See `docs/adr/`
- API specification: See `docs/api/`
- Security model: See `SECURITY.md`
- Deployment: See `docs/deployment/`
