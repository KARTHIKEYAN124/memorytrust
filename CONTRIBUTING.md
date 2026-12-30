# Contributing

## Workflow

1. Create a focused branch from the current upstream default branch.
2. Read `README.md` and `CLAUDE.md` for supported deployment modes and commands.
3. Implement the smallest complete change that solves the problem.
4. Add or update tests for behavior and API contract changes.
5. Update documentation that describes changed workflows.
6. Run the relevant checks before submitting a pull request.

Do not commit build outputs, logs, `.venv`, `node_modules`, `.env` files,
credentials, or fabricated research results. Do not use hard-reset/rebase/push
operations on someone else's work without permission.

## Standards

- Java: Spring Boot, Jakarta validation, Java 21, immutable Flyway migrations.
- Python: Python 3.11, typed interfaces, Pydantic models, isolated virtual
  environments, no global package installation.
- TypeScript: strict types, accessible UI controls, no secrets exposed through
  public environment variables.
- Fix production defects rather than changing tests to accept broken behavior.
- Use mocks for unit-test infrastructure; use real PostgreSQL and containers for
  migration and integration verification where available.
- Preserve backward compatibility for public SDK methods where practical and
  document intentional contract changes.

## Checks

At minimum, run checks for every component you change:

- Web: `npm run format:check`, `npm run type-check`, `npm run lint`, `npm run build`
- Java: `mvn test`
- Python services and MCP: `python -m pytest -q` in each package using the
  project's Python 3.11 virtual environment
- SDKs: Python pytest and TypeScript build plus `npm test -- --run`
- Containers: build affected Dockerfiles and validate Compose configuration

Pull requests should explain the change, verification performed, limitations,
and any migration or deployment effects. Use conventional commits such as
`feat:`, `fix:`, `docs:`, `test:`, and `chore:`.

## Security

Report vulnerabilities privately as described in `SECURITY.md`. Never include
secrets or real user memories in tests or issues.
