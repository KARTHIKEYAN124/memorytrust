# MemoryTrust Testing Infrastructure & CI/CD Pipelines

Complete testing infrastructure and GitHub Actions CI/CD pipelines for MemoryTrust, including automated testing, security scanning, and deployment workflows.

## Overview

This setup provides:
- **Comprehensive test suites** across unit, integration, security, end-to-end, and performance testing
- **GitHub Actions workflows** for continuous integration and deployment
- **Automated security scanning** including OWASP, SonarQube, Snyk, and Trivy
- **Multi-environment deployments** with health checks and rollback capabilities
- **Performance benchmarking** with latency and throughput analysis

## Deliverables

### GitHub Actions Workflows

Located in `.github/workflows/`:

#### 1. **ci.yml** - Main CI Pipeline
- **Lint & Format Checks**
  - ESLint for TypeScript
  - Checkstyle for Java
  - Prettier formatting validation

- **Dependency Auditing**
  - npm audit for Node dependencies
  - OWASP Dependency Check for Maven

- **Type Checking**
  - TypeScript type checking
  - Java compilation verification

- **Unit Tests** (Parallel)
  - Java: JUnit 5 with Maven
  - TypeScript: Jest
  - Test result publishing

- **Integration Tests**
  - Testcontainers (PostgreSQL, Redis, Kafka)
  - Full workflow testing
  - Concurrent request scenarios

- **Docker Build**
  - Multi-service images
  - GitHub Container Registry push
  - Build caching with gha

- **Security Scanning**
  - OWASP Dependency Check
  - Trivy vulnerability scanning
  - SARIF report upload to GitHub Security

- **SBOM Generation**
  - CycloneDX format
  - Artifact retention

**Trigger:** Push to main/develop, Pull requests

#### 2. **security-scan.yml** - Security Pipeline
- **Static Analysis (SAST)**
  - SonarQube scanning
  - SpotBugs for Java
  - PMD for Java
  - Semgrep for code patterns

- **Dependency Scanning**
  - OWASP Dependency Check
  - npm audit
  - Snyk integration (if configured)

- **Container Scanning**
  - Trivy image scanning
  - High/Critical severity reporting

- **Secret Scanning**
  - TruffleHog scanning

- **License Compliance**
  - Maven license plugin
  - npm package licenses

**Trigger:** Push to main/develop, Weekly schedule, Manual

#### 3. **deploy-staging.yml** - Staging Deployment
- **Build & Push**
  - Docker image build
  - GitHub Container Registry push
  - Metadata extraction

- **ECS Deployment**
  - Task definition update
  - Service update with rolling deployment
  - Wait for stabilization

- **Smoke Tests**
  - API health checks
  - Service connectivity verification
  - Database connectivity
  - Redis connectivity
  - Kafka connectivity

**Trigger:** Push to develop branch

#### 4. **deploy-production.yml** - Production Deployment
- **Approval Gate**
  - Manual environment approval required

- **Build & Push**
  - Docker image build and push
  - SBOM generation

- **Deployment Strategy**
  - Blue-green with 200% max (100 tasks max → 200 tasks during transition)
  - 100% minimum healthy to maintain availability
  - Automatic rollback on failure

- **Health Checks**
  - 30 retries with 10s intervals
  - Response time monitoring
  - Error rate checking
  - Database integrity validation

- **Failure Handling**
  - Automatic rollback to previous task definition
  - GitHub issue creation for incidents

**Trigger:** Push to main branch, requires approval

### Test Suites

#### 1. Integration Tests (`tests/integration/`)

**Java** - `MemoryIngestionIntegrationTest.java`
- Full memory ingestion workflow
- Testcontainers: PostgreSQL, Redis, Kafka
- 10+ test cases covering:
  - Basic memory ingestion
  - Memory retrieval by ID
  - Semantic search
  - Memory versioning
  - Kafka event processing
  - Redis caching
  - Concurrent ingestion
  - Prompt injection detection
  - Tenant isolation
  - Cross-user leakage prevention

**Python** - `test_memory_ingestion.py`
- RESTful API integration testing
- 15+ test cases covering:
  - Basic memory operations (CRUD)
  - Semantic search
  - Concurrent ingestion
  - Input validation
  - Caching verification
  - Database persistence
  - Bulk operations
  - Filtering and sorting
  - Authorization checks
  - Tenant isolation

**Features:**
- Uses Testcontainers for PostgreSQL, Redis, Kafka
- Automatic container lifecycle management
- Concurrent request handling
- Database fixtures and cleanup

#### 2. Security Tests (`tests/security/`)

**Java** - `MemoryPoisoningTest.java`
- Security and poisoning prevention validation
- 15+ test cases covering:
  - SQL injection detection
  - Prompt injection patterns (8+ payloads)
  - LDAP injection prevention
  - XSS payload blocking (5+ vectors)
  - Sensitive information filtering (API keys, PII, credit cards)
  - Authorization bypass prevention
  - Tenant isolation enforcement
  - Cross-user memory leakage
  - Rate limiting
  - Security audit logging
  - Privilege escalation prevention
  - Input size limit enforcement
  - Concurrent modification protection

#### 3. End-to-End Tests (`tests/end-to-end/`)

**TypeScript** - `e2e.spec.ts` with Playwright
- Complete user workflows
- 20+ test scenarios covering:
  - **Authentication:**
    - Login page display
    - Valid credentials acceptance
    - Invalid credentials rejection
    - Logout functionality

  - **Memory Management:**
    - Create new memories
    - Display memory details
    - Edit memories
    - Delete memories
    - View memory history

  - **Search:**
    - Keyword search
    - Tag filtering
    - Source filtering
    - Semantic similarity search

  - **Conflict Resolution:**
    - Conflict detection
    - Auto-resolution (higher confidence)
    - Manual resolution

  - **Graph Visualization:**
    - Memory relationship graph
    - Navigation between related memories
    - Zoom and pan interactions

  - **Settings:**
    - Privacy settings
    - Data encryption preferences
    - Data export
    - Account deletion requests

  - **Error Handling:**
    - Network error recovery
    - Validation error display
    - Server error handling

**Configuration:** `playwright.config.ts`
- Multi-browser testing (Chromium, Firefox, WebKit)
- Mobile viewport testing (Pixel 5, iPhone 12)
- Screenshot and video capture on failure
- HTML and JUnit report generation

#### 4. Performance Tests (`tests/performance/`)

**Python** - `test_retrieval_latency.py`
- Load testing and latency analysis
- 10+ test scenarios measuring:
  - Single memory retrieval (P50<50ms, P95<100ms, P99<500ms)
  - List operations (P50<100ms, P95<300ms)
  - Semantic search (P50<200ms, P95<500ms)
  - Concurrent retrieval (10 workers, P50<150ms, P95<400ms)
  - Cache hit vs miss comparison
  - Throughput analysis (>100 req/s target)
  - Ingestion latency (P50<100ms)
  - Batch ingestion (100 memories)
  - Scalability testing (100→1000 datasets)

**Metrics Captured:**
- P50, P95, P99 percentiles
- Mean, min, max, stdev
- Throughput (requests/second)
- Cache efficiency ratios

### Supporting Configuration Files

#### `tests/conftest.py` - Pytest Fixtures
- PostgreSQL connection fixture
- Redis client fixture
- Kafka producer/consumer fixtures
- HTTP API client fixture
- Database cleanup fixtures
- Authentication fixtures
- Tenant fixtures

#### `tests/pytest.ini` - Pytest Configuration
- Test discovery patterns
- Marker definitions (integration, security, performance, unit, e2e, smoke, slow)
- Coverage settings
- Output formatting

#### `tests/requirements.txt` - Python Dependencies
- pytest, pytest-cov, pytest-asyncio
- httpx, requests (HTTP clients)
- psycopg2 (PostgreSQL)
- redis, kafka-python (messaging)
- pydantic (validation)
- Coverage tools and linters

#### `tests/end-to-end/package.json` - E2E Dependencies
- @playwright/test
- Multiple test scripts (headed, debug, per-browser)

#### `tests/end-to-end/playwright.config.ts` - Playwright Configuration
- Base URL configuration
- Multi-browser setup
- Mobile device testing
- Reporter configuration (HTML, JSON, JUnit)
- Screenshot/video capture
- Trace collection
- Timeout settings

#### `services/memory-core/src/test/resources/application-integration-test.properties`
- Test-specific Spring Boot configuration
- Testcontainers settings
- Database configuration overrides
- Kafka consumer group for tests

#### `.github/dependency-check-suppressions.xml`
- OWASP Dependency Check suppressions
- False positive handling
- Test dependency exemptions

### Makefile Commands

Comprehensive make targets for local development:

```bash
# Testing
make test                    # Run all tests
make test-unit              # Unit tests only
make test-unit-java         # Java unit tests
make test-unit-typescript   # TypeScript unit tests
make test-integration       # Integration tests
make test-integration-java  # Java integration tests
make test-integration-python # Python integration tests
make test-security          # Security tests
make test-security-java     # Java security tests
make test-security-python   # Python security tests
make test-e2e              # End-to-end tests (headless)
make test-e2e-headed       # E2E tests with visible browser
make test-performance      # Performance tests
make test-watch            # Tests in watch mode
make coverage              # Generate all coverage reports

# Development
make dev                    # Start development environment
make docker-up              # Start Docker services
make docker-down            # Stop Docker services
make migrate                # Run database migrations

# Code Quality
make lint                   # Run all linters
make lint-java              # Lint Java
make lint-web               # Lint TypeScript
make format                 # Format all code
make format-java            # Format Java
make format-web             # Format TypeScript
make analyze                # Static analysis
make security-check         # Run security checks

# Building
make build                  # Build all services
make build-java             # Build Java
make build-web              # Build frontend
make docker-build           # Build Docker images

# Utilities
make clean                  # Clean build artifacts
make version                # Show version info
make install-deps           # Install all dependencies
make sbom                   # Generate SBOM
```

## Usage

### Local Development

1. **Start services:**
   ```bash
   make docker-up
   make migrate
   ```

2. **Run tests:**
   ```bash
   # All tests
   make test

   # Specific test type
   make test-integration
   make test-security
   make test-e2e
   make test-performance
   ```

3. **Generate reports:**
   ```bash
   make coverage
   ```

### CI/CD Workflows

**Pull Requests:**
- CI pipeline runs automatically
- Security scan runs automatically
- All checks must pass before merge

**Merge to Develop:**
- CI pipeline runs
- Security scan runs
- Automatic deployment to staging (if passing)

**Merge to Main (Release):**
- CI pipeline runs
- Security scan runs
- Automatic build and push
- Production deployment requires manual approval
- Automatic health checks and rollback on failure

## Performance Baselines

Target latencies for memory operations:

| Operation | P50 | P95 | P99 |
|-----------|-----|-----|-----|
| Single retrieval | <50ms | <100ms | <500ms |
| Search | <200ms | <500ms | <1000ms |
| Ingestion | <100ms | <300ms | <1000ms |
| List (10 items) | <100ms | <300ms | <500ms |

Minimum throughput: **100+ requests/second**

## Security Coverage

- **15+ injection attack patterns** tested
- **8+ XSS vectors** validated
- **Sensitive information** (PII, API keys, credentials) filtering
- **Cross-tenant isolation** enforcement
- **Cross-user memory leakage** prevention
- **Authorization bypass** protection
- **Rate limiting** validation
- **Concurrent modification** protection

## Deployment Safety

**Staging:**
- Smoke tests after deployment
- Service connectivity verification
- Database and cache validation
- Kafka connectivity check

**Production:**
- Manual approval gate
- Health checks with 30 retries
- Rolling deployment (200% max, 100% min)
- Response time monitoring
- Error rate tracking
- Database integrity verification
- Automatic rollback on failure
- Post-deployment verification

## File Locations

```
.github/workflows/
├── ci.yml                               # Main CI pipeline
├── security-scan.yml                    # Security scanning
├── deploy-staging.yml                   # Staging deployment
├── deploy-production.yml                # Production deployment
└── dependency-check-suppressions.xml    # OWASP DC suppressions

services/memory-core/src/test/resources/
└── application-integration-test.properties

tests/
├── conftest.py                          # Pytest fixtures
├── pytest.ini                           # Pytest configuration
├── requirements.txt                     # Python dependencies
├── README.md                            # Test documentation
├── integration/
│   ├── MemoryIngestionIntegrationTest.java
│   └── test_memory_ingestion.py
├── security/
│   └── MemoryPoisoningTest.java
├── end-to-end/
│   ├── e2e.spec.ts
│   ├── playwright.config.ts
│   └── package.json
└── performance/
    └── test_retrieval_latency.py
```

## Next Steps

1. **Configure secrets** in GitHub Settings:
   - AWS credentials and role
   - SonarQube token
   - Snyk token
   - Staging/production URLs

2. **Update environment URLs**:
   - `.github/workflows/deploy-staging.yml` - Staging URL
   - `.github/workflows/deploy-production.yml` - Production URL

3. **Customize performance thresholds** in:
   - `tests/performance/test_retrieval_latency.py`

4. **Add team notifications** (optional):
   - Slack webhooks for deployment status
   - Email for critical failures

5. **Monitor in production**:
   - Prometheus + Grafana dashboards
   - OpenTelemetry tracing (Jaeger)
   - ECS CloudWatch logs

## References

- [GitHub Actions Documentation](https://docs.github.com/en/actions)
- [Testcontainers Documentation](https://www.testcontainers.org/)
- [Playwright Documentation](https://playwright.dev/)
- [pytest Documentation](https://docs.pytest.org/)
- [OWASP Testing Guide](https://owasp.org/www-project-web-security-testing-guide/)
