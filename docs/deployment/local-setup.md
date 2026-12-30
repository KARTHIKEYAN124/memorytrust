# Local setup

For the canonical quick start and API examples, see the root `README.md`.

## Hosted workspace

```bash
cd apps/web
npm ci
npm run dev
```

Set `BLOB_READ_WRITE_TOKEN` in `apps/web/.env.local` to use private accounts,
or `NEXT_PUBLIC_DEMO_ONLY=true` for the non-persistent demo. There are no
built-in credentials.

## Full services

```bash
cp .env.example .env
# Replace development secrets before any shared deployment.
docker compose up --build
```

- Dashboard: http://localhost:3000
- Spring API: http://localhost:8080/api/v1
- AI engine: http://localhost:8000/api/v1
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3001 (development credentials in Compose)
- Jaeger: http://localhost:16686
- Kafka UI: http://localhost:8081

Flyway runs automatically when the Spring application starts. Register an
account through the UI. The Compose database credentials are development-only.

## Verification

```bash
cd services/memory-core && mvn test
cd ../ai-engine && .venv/Scripts/python.exe -m pytest -q
cd ../memory-worker && ../ai-engine/.venv/Scripts/python.exe -m pytest -q
cd ../../apps/web && npm run format:check && npm run type-check && npm run lint && npm run build
```

Run migrations against real PostgreSQL with Docker available. Do not claim that
H2-only unit tests validate production migration behavior.

## Troubleshooting

```bash
docker compose ps
docker compose logs -f memory-core
docker compose logs -f ai-engine
docker compose logs -f web
```

If the dashboard's full-service API URL is configured, set
`NEXT_PUBLIC_API_URL=http://localhost:8080` and
`MEMORYTRUST_CORE_URL=http://memory-core:8080` for the Next.js server rewrite.
For hosted-workspace mode, leave both unset and configure Blob storage instead.
