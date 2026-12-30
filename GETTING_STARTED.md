# Getting started

The canonical setup, API examples, and verification commands are in
[README.md](README.md).

## Try the browser workspace

```bash
cd apps/web
npm ci
npm run dev
```

Configure `BLOB_READ_WRITE_TOKEN` in `apps/web/.env.local` to use private
accounts, or set `NEXT_PUBLIC_DEMO_ONLY=true` for a non-persistent demo.

## Run the full services

```bash
docker compose up --build
```

The Spring API is at `http://localhost:8080/api/v1`, the AI engine at
`http://localhost:8000/api/v1`, and the web dashboard at
`http://localhost:3000`. Migrations run automatically with Spring Boot.
Register through the UI; there is no built-in demo password.
