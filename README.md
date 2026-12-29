# MemoryTrust — Secure and Self-Repairing AI Memory Infrastructure

## Overview

MemoryTrust is a production-grade, research-driven system for securing AI memories against poisoning, contradictions, hallucinations, and unauthorized access. It serves as both a commercial platform for AI developers and a comprehensive research contribution in memory governance for long-horizon AI agents.

### Key Features

- **Provenance Tracking**: Every memory retains verifiable source information
- **Contradiction Detection**: Identifies conflicting memories and legitimate updates
- **Temporal Validity**: Manages time-sensitive information and expiration
- **Self-Repair**: Detects corrupted memories and proposes evidence-based corrections
- **Security Screening**: Prevents prompt injection and malicious memory modifications
- **Knowledge Graph**: Visualizes dependencies between memories
- **Privacy Controls**: User-driven deletion, access controls, and data retention
- **Secure Retrieval**: Hybrid semantic + authority-based ranking
- **Audit Trail**: Complete accountability for all memory operations
- **Multi-Agent Support**: Integrates with LangGraph, LangChain, Anthropic, OpenAI, and custom agents

## Architecture

```
External AI Agents / Personal Assistants
        ↓
   REST API / SDK / MCP
        ↓
   Authentication & Authorization
        ↓
   Memory Governance Engine
        ├─ Memory Ingestion Pipeline
        ├─ Memory Retrieval Engine
        └─ Memory Management Layer
        ↓
   Memory Intelligence Engine
        ├─ Provenance Engine
        ├─ Contradiction Detection
        └─ Security Screening
        ↓
   Knowledge Dependency Graph
        ↓
   Memory Repair Engine
        ↓
   PostgreSQL (source of truth)
        ├─ pgvector (embeddings)
        ├─ Redis (caching)
        ├─ Kafka (events)
        └─ Neo4j (optional graph)
```

## Quick Start

### Prerequisites

- Docker & Docker Compose
- Git
- Node.js 18+ (for local frontend development)
- Java 21+ (for local backend development)
- Python 3.11+ (for local AI engine development)

### Local Development

```bash
# Clone repository
git clone https://github.com/[org]/memorytrust.git
cd memorytrust

# Setup environment
cp .env.example .env

# Start all services
docker compose up -d

# Wait for services to initialize
sleep 15

# Run migrations
docker compose exec memory-core ./gradlew flywayMigrate

# Access dashboard
open http://localhost:3000
```

**Default credentials:** `demo@example.com` / `demo_password` (development only)

### Testing

```bash
# Run all tests
docker compose exec memory-core ./gradlew test
docker compose exec ai-engine pytest

# Run integration tests
docker compose exec memory-core ./gradlew integrationTest

# Run security tests
docker compose exec memory-core ./gradlew securityTest

# Check dashboards
open http://localhost:3000     # Frontend
open http://localhost:9090     # Prometheus
open http://localhost:3001     # Grafana
open http://localhost:16686    # Jaeger
```

## API Quick Reference

### Authentication

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "user@example.com", "password": "password"}'
```

### Create Memory

```bash
curl -X POST http://localhost:8080/api/v1/memories \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "content": "User prefers Java for backend",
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

### Detect Contradictions

```bash
curl -X GET http://localhost:8080/api/v1/conflicts \
  -H "Authorization: Bearer $TOKEN"
```

### View Knowledge Graph

```bash
curl -X GET http://localhost:8080/api/v1/memories/{id}/dependencies \
  -H "Authorization: Bearer $TOKEN"
```

## Developer Integration

### Python SDK

```python
from memorytrust import MemoryTrust

client = MemoryTrust(
    api_key="your-api-key",
    base_url="https://api.example.com"
)

# Add a memory
client.memories.add(
    user_id="user-001",
    content="User prefers async/await for concurrency",
    source_type="direct_user_statement"
)

# Search memories
results = client.memories.search(
    user_id="user-001",
    query="What concurrency patterns does the user prefer?"
)

# View memory history
history = client.memories.get_history(memory_id="mem_001")

# Report a conflict
client.memories.report_conflict(
    memory_id_a="mem_001",
    memory_id_b="mem_002",
    reason="Contradictory information about user preferences"
)
```

### TypeScript SDK

```typescript
import { MemoryTrust } from '@memorytrust/sdk';

const client = new MemoryTrust({
  apiKey: 'your-api-key',
  baseUrl: 'https://api.example.com'
});

// Add a memory
await client.memories.add({
  userId: 'user-001',
  content: 'User prefers TypeScript over JavaScript',
  sourceType: 'DIRECT_USER_STATEMENT'
});

// Search
const results = await client.memories.search({
  userId: 'user-001',
  query: 'programming language preferences'
});

// Get trust assessment
const trust = await client.memories.getTrustAssessment(memoryId);
console.log(`Trust score: ${trust.trustScore}`);
```

## Research

MemoryTrust contributes to AI safety research with:

- **Provenance-aware memory governance** reducing hallucinations
- **Contradiction detection** improving consistency
- **Self-repair mechanisms** mitigating poisoning
- **Comprehensive benchmarks** for memory security
- **Reproducible experiments** comparing baselines

See `research/` directory for:
- Literature review
- Benchmark dataset
- Experiment configurations
- Results and analysis

## Security

MemoryTrust implements defense-in-depth:

- ✅ OIDC-based authentication
- ✅ Short-lived JWT tokens
- ✅ Role-based access control (RBAC)
- ✅ Attribute-based memory permissions
- ✅ Tenant isolation with row-level security
- ✅ Encryption in transit (TLS) and at rest
- ✅ Input validation and output encoding
- ✅ Rate limiting
- ✅ Audit logging
- ✅ Prompt injection detection
- ✅ Memory poisoning screening

See `SECURITY.md` for threat model and security considerations.

## Deployment

### Local/Development

```bash
docker compose up
```

### Staging (Railway/VPS)

```bash
./scripts/deploy-staging.sh
```

### Production (AWS)

```bash
cd infrastructure/terraform
terraform plan
terraform apply
```

See `docs/deployment/` for detailed instructions.

## Monitoring

- **Metrics**: Prometheus at `localhost:9090`
- **Dashboards**: Grafana at `localhost:3001`
- **Traces**: Jaeger at `localhost:16686`
- **Logs**: Structured JSON logs with correlation IDs

## Documentation

- `docs/architecture/` — System design and decisions
- `docs/api/` — REST API specification
- `docs/security/` — Security model and threat analysis
- `docs/deployment/` — Deployment guides
- `CLAUDE.md` — Development guide
- `SECURITY.md` — Security considerations

## Contributing

1. Fork the repository
2. Create feature branch (`git checkout -b feat/your-feature`)
3. Implement with tests
4. Commit (`git commit -m "feat: your feature"`)
5. Push and create pull request
6. Code review and merge
7. Automatic deployment to staging
8. Manual approval for production

## Research Citation

If you use MemoryTrust in research, please cite:

```bibtex
@software{memorytrust2026,
  title={MemoryTrust: Secure and Self-Repairing AI Memory Infrastructure},
  author={Your Name},
  year={2026},
  url={https://github.com/[org]/memorytrust}
}
```

## License

MemoryTrust is released under the MIT License. See `LICENSE` for details.

## Support

- **Issues**: GitHub Issues
- **Discussion**: GitHub Discussions
- **Email**: contact@example.com
- **Docs**: https://memorytrust.dev/docs

## Acknowledgments

This project combines research insights from:
- Memory governance frameworks
- AI safety literature
- Knowledge graph systems
- Database reliability engineering
- Privacy-preserving systems

## Status

**Current Phase**: Core backend and frontend implementation (Phases 1-7)

**Latest Updates**:
- ✅ Repository structure initialized
- 🔄 Database schema being generated
- 🔄 Backend services being built
- 🔄 Frontend being developed
- 📋 Testing infrastructure queued

**Next Milestone**: Integrated local environment with working API endpoints

---

**Last Updated**: 2026-12-29
