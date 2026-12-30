# Testing guide

## Test layers

- **Unit tests** cover business logic with external infrastructure mocked.
- **JPA/API integration tests** use the real application context and an isolated
  H2 database with PostgreSQL-compatible domains.
- **Python service tests** exercise embeddings, trust, contradictions, repair,
  worker event handling, and MCP tools.
- **SDK contract tests** verify actual request methods, paths, query parameters,
  body fields, response envelopes, authentication, and model parsing.
- **Container/integration verification** requires Docker and real PostgreSQL;
  it is separate from H2 unit coverage.
- **Hosted-workspace smoke tests** exercise registration/login, HttpOnly
  cookies, memories, conflicts, resolution, repair, metrics, and logout.

Do not suppress failures with `|| true` or replace a failing test's intended
behavior merely to make it pass.

## Commands

```bash
# Java and JPA integration
cd services/memory-core
mvn test

# AI engine, worker, and MCP
cd services/ai-engine
.venv/Scripts/python.exe -m pytest -q
cd ../memory-worker
../ai-engine/.venv/Scripts/python.exe -m pytest -q
cd ../../packages/mcp-server
../../services/ai-engine/.venv/Scripts/python.exe -m pytest -q

# SDKs
cd ../python-sdk
../../services/ai-engine/.venv/Scripts/python.exe -m pytest -q
cd ../typescript-sdk
npm ci
npm run build
npm test -- --run

# Web
cd ../../apps/web
npm ci
npm run format:check
npm run type-check
npm run lint
npm run build
```

Use Unix `.venv/bin/python` paths instead of Windows paths on Linux/macOS.
On newer JDKs with the current Mockito/Byte Buddy version, use
`mvn test '-DargLine=-Dnet.bytebuddy.experimental=true'`.

## Coverage and integrity

- Java: `mvn test` writes JUnit reports to `target/surefire-reports`.
- Python: pytest writes terminal and HTML coverage where configured.
- TypeScript SDK: `npm test -- --coverage` if a coverage provider is configured.
- CI runs the same commands without suppressing failures.

When changing API contracts, update backend DTOs, UI types, both SDKs, and
contract tests together. When changing database mappings, add a new Flyway
migration and validate it with real PostgreSQL rather than relying only on H2.

## Troubleshooting

Use `mvn -e test` for detailed Spring failures. Check test resources for
isolated H2 domains and mocked Kafka/Redis beans. Do not point tests at a
developer's production-like database or external credentials.
