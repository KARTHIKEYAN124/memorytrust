# Security model and reporting

## Implemented controls

- Spring Security authenticates bearer JWTs and enforces role-based admin
  permissions. Public routes are limited to registration, login, token refresh,
  and health checks.
- Workspace access checks resolve the caller's user and active workspace
  membership. Unknown users, workspaces, and unauthorized actions are denied.
- The hosted Next.js workspace uses opaque random session tokens in HttpOnly,
  SameSite=Lax cookies, `scrypt` password derivation, request-body limits, and
  same-origin checks for mutations.
- Hosted-workspace writes use compare-and-swap preconditions on private Blob
  objects. Conflicting updates fail instead of silently overwriting data.
- Encryption helpers support versioned AES-256-GCM keys. Old key versions remain
  available for explicitly versioned migration; production keys must be managed
  outside source control.
- The test suite covers authentication, authorization, input validation,
  encryption, repair, privacy, and several attack scenarios.

## Important limitations

- This is not a certification, penetration-test report, or guarantee of complete
  protection against prompt injection or memory poisoning.
- Hosted-workspace Blob storage is a single-workspace/small-deployment backend,
  not a replacement for PostgreSQL tenant isolation, relational transactions, or
  managed secrets infrastructure.
- The full services require correctly provisioned TLS, secret rotation,
  PostgreSQL access controls, Kafka security, Redis authentication, network
  policies, and database retention policies at deployment time.
- OIDC, MFA, device fingerprinting, universal row-level security, and backup
  erasure are not claimed as completed features.
- Encryption keys must not be regenerated on process restart when historical
  encrypted data remains. Store each required key version durably and rotate
  with an explicit migration plan.

## Reporting a vulnerability

Open a private security advisory on the repository instead of publishing
credentials, user data, or an exploitable memory sample. Include the affected
version, configuration, reproduction steps, impact, and any relevant logs with
secrets removed.

## Pre-deployment checklist

- Generate strong, unique JWT/database/Blob/encryption secrets.
- Configure HTTPS, CORS allowlists, secure cookies, and least-privilege service
  accounts.
- Apply Flyway migrations against a disposable database copy and test rollback.
- Exercise user/workspace isolation and API-key revocation in the target
  environment.
- Establish database backups, Blob retention, audit retention, and deletion
  verification procedures.
- Run integration, security, dependency, container, and infrastructure checks;
  review findings rather than treating a green build as a security audit.
