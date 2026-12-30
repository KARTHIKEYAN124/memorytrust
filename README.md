# MemoryTrust

Memory governance for long-horizon AI agents: provenance, conflict detection,
quarantine, repair workflows, and auditable memory history.

## Repository

| Path | Purpose |
| --- | --- |
| `apps/web` | Next.js dashboard and optional hosted workspace API |
| `services/memory-core` | Java 21 / Spring Boot memory governance API |
| `services/ai-engine` | FastAPI embeddings, trust, contradiction, and repair analysis |
| `services/memory-worker` | Kafka event processor and projections |
| `packages/python-sdk` | Python client for Spring and hosted-workspace APIs |
| `packages/typescript-sdk` | TypeScript client for Spring and hosted-workspace APIs |
| `packages/mcp-server` | Model Context Protocol integration |
| `research` | Datasets, experiments, and benchmark code |
| `docs` | Architecture, deployment, API, and security documentation |

## Two ways to run

### 1. Hosted workspace (Next.js)

This path provides browser accounts, agents, memories, conflict resolution,
quarantine, repairs, settings, and a source graph. It is the fastest way to try
the product without Java, PostgreSQL, Redis, or Kafka.

```bash
cd apps/web
npm ci
npm run dev
```

Open http://localhost:3000 and create an account. This mode requires a private
Vercel Blob store:

```bash
BLOB_READ_WRITE_TOKEN=your-token
```

Set it in `apps/web/.env.local` (never commit real credentials). Use
`NEXT_PUBLIC_DEMO_ONLY=true` for the non-persistent landing-page demo instead.

**Storage model:** each account is stored in its own private Blob object using
atomic compare-and-swap updates. Sessions are random opaque tokens in
`HttpOnly`, `SameSite=Lax` cookies; passwords use `scrypt`. This is a
single-workspace deployment, not a horizontally scalable database. Back up the
Blob store before deleting it.

### 2. Full services (Docker Compose)

Requirements: Docker Compose, Java 21 for local Java work, Python 3.11 for local
Python work, and Node.js 22 for local frontend work.

```bash
docker compose up --build
```

The Spring API runs at `http://localhost:8080/api/v1`, the AI engine at
`http://localhost:8000/api/v1`, and the dashboard at `http://localhost:3000`.
Flyway runs automatically when Spring starts; no Gradle command is required.
The local database password is development-only. Create an account through the
UI, then use the returned access token for API requests.

Stop services with `docker compose down`. Add `-v` only when you intend to
remove local development data.

### Core API examples

Replace `WORKSPACE_ID` and `TOKEN` with values from your workspace and login.
Spring responses are camelCase and use `accessToken` and `refreshToken`.

```bash
# Login
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"usernameOrEmail":"user@example.com","password":"your-password"}'

# Create a memory (externalId is required and must be unique per workspace)
curl -X POST http://localhost:8080/api/v1/memories \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "externalId":"preference-001",
    "workspaceId":1,
    "agentId":"agent-001",
    "content":"User prefers Java for backend",
    "category":"PREFERENCE",
    "sourceContext":"Direct user statement"
  }'

# List memories
curl "http://localhost:8080/api/v1/memories/workspace/1?page=0&size=20" \
  -H "Authorization: Bearer $TOKEN"

# List unresolved conflicts
curl "http://localhost:8080/api/v1/conflicts/workspace/1/unresolved" \
  -H "Authorization: Bearer $TOKEN"
```

## SDKs

Both SDK clients target the Spring API by default. Set `demo=True` (Python) or
`demo: true` (TypeScript) to use the hosted-workspace envelope and cookie
sessions. `workspaceId` is required for Spring memory operations; authentication
returns a bearer access token.

```python
from memorytrust import MemoryTrust

with MemoryTrust(
    api_base_url="http://localhost:8080",
    api_key="your-access-token",
    workspace_id=1,
) as client:
    memory = client.add_memory(
        agent_id="agent-001",
        content="User prefers async/await for concurrency",
        external_id="preference-async-001",
    )
    from memorytrust.models import SearchQuery
    results = client.search_memories(SearchQuery(query="async"))
```

```typescript
import { MemoryTrust } from '@memorytrust/sdk';

const client = new MemoryTrust({
  baseURL: 'http://localhost:8080',
  apiKey: 'your-access-token',
  workspaceId: 1,
});
const memory = await client.addMemory('agent-001', 'User prefers TypeScript', {
  externalId: 'preference-typescript-001',
});
```

See the package tests for mocked request/response examples covering Spring and
hosted-workspace authentication, memories, conflicts, validation, and repair.

## Verification

```bash
# Web
cd apps/web
npm ci
npm run format:check
npm run type-check
npm run lint
npm run build

# Spring (Java 21 recommended)
cd services/memory-core
mvn test

# AI engine, worker, and MCP (Python 3.11 virtual environment)
cd services/ai-engine
.venv\Scripts\python.exe -m pytest -q

cd ..\memory-worker
..\ai-engine\.venv\Scripts\python.exe -m pytest -q

cd ../../packages/mcp-server
..\..\services\ai-engine\.venv\Scripts\python.exe -m pytest -q

# SDKs
cd ../python-sdk
..\..\services\ai-engine\.venv\Scripts\python.exe -m pytest -q
cd ../typescript-sdk
npm ci
npm run build
npm test -- --run
```

On Windows with a newer JDK, use
`mvn test '-DargLine=-Dnet.bytebuddy.experimental=true'`.
Docker Compose integration and migration validation require a running Docker
engine; the unit suites use an isolated H2 schema and mocked Kafka/Redis.

## Security and production notes

- Authentication and role enforcement are implemented in Spring Security and in
  the hosted-workspace API. Workspace access is checked using membership.
- `JWT_SECRET`, database credentials, Blob tokens, and encryption keys must be
  supplied through deployment secrets, not committed defaults.
- `security.encryption.master-key` accepts a 256-bit hex AES key. Retain every
  key version needed to decrypt historical data; use `generateNewMasterKey`
  followed by explicit data migration.
- Hosted-workspace storage is suitable for evaluation/small deployments. Use the
  Spring/PostgreSQL path for durable multi-service workloads.
- Review `SECURITY.md` and deployment documentation before exposing either
  application to the public internet. Do not rely on documentation as a
  substitute for a production threat review.

## Documentation and contribution

- `docs/` — architecture, API, deployment, and operational guides
- `research/` — research methodology and reproducibility artifacts
- `CONTRIBUTING.md` — development workflow
- `SECURITY.md` — security model and reporting

Use conventional commits and run the relevant checks before opening a pull
request. Never commit secrets, generated build outputs, or fabricated benchmark
results.

## License

MIT; see `LICENSE`.
