# Development guide

## Stack

- Next.js / React / TypeScript dashboard and hosted-workspace API
- Java 21 / Spring Boot core API with PostgreSQL, pgvector, Redis, and Kafka
- Python 3.11 / FastAPI AI engine and background worker
- Docker Compose for service integration; Maven for Java; npm for TypeScript

## Principles

1. Treat memories as sensitive data. Enforce authorization and workspace
   membership in production handlers, not just in the UI.
2. Preserve provenance and timestamps with every memory mutation.
3. PostgreSQL is the full-service source of truth. Redis and graph projections
   are derived state.
4. Prefer repair and version history over unrecorded destructive edits.
5. Publish honest research results, including failures and limitations.
6. Do not commit secrets, generated files, logs, local environments, or
   fabricated demo results.

## Conventions

- Java: Spring Boot, Jakarta validation, Flyway migrations. Migrations are
  immutable after release; add new migration versions for changes.
- Python: typed function signatures, Pydantic request/response models, isolated
  Python 3.11 virtual environments, no global dependency installation.
- TypeScript: strict types, accessible controls, no browser-only credentials in
  public bundles. Format with Prettier and run the type checker and linter.
- Hosted workspace: account records use private Blob storage with conditional
  writes. Return an explicit conflict response when storage preconditions fail.
- Tests: fix production defects rather than changing expectations to hide them.
  Use mocks for external Kafka/Redis in unit tests and real PostgreSQL for
  migration/integration checks when Docker is available.

## Typical checks

```bash
cd apps/web && npm ci && npm run format:check && npm run type-check && npm run lint && npm run build
cd services/memory-core && mvn test
cd services/ai-engine && .venv/Scripts/python.exe -m pytest -q
cd ../memory-worker && ../ai-engine/.venv/Scripts/python.exe -m pytest -q
cd ../../packages/mcp-server && ../../services/ai-engine/.venv/Scripts/python.exe -m pytest -q
cd ../python-sdk && ../../services/ai-engine/.venv/Scripts/python.exe -m pytest -q
cd ../typescript-sdk && npm ci && npm run build && npm test -- --run
```

Use the equivalent Unix virtual-environment paths on Linux/macOS. See README.md
for supported deployment modes and API examples.

## Pull requests

Use a focused branch and conventional commit messages. Include relevant tests,
keep API request/response types synchronized across clients, update this guide
when architecture or workflows change, and ensure CI passes. Never push
secrets. Do not mark an implementation production-ready until deployment,
migration, health, rollback, and security checks have actually been exercised.
