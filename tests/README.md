# MemoryTrust Testing Infrastructure

Comprehensive testing infrastructure for MemoryTrust including unit tests, integration tests, security tests, end-to-end tests, and performance benchmarks.

## Directory Structure

```
tests/
├── integration/          # Integration tests with Testcontainers
│   ├── MemoryIngestionIntegrationTest.java
│   └── test_memory_ingestion.py
├── security/            # Security and poisoning prevention tests
│   └── MemoryPoisoningTest.java
├── end-to-end/          # Playwright E2E tests
│   ├── e2e.spec.ts
│   ├── playwright.config.ts
│   └── package.json
├── performance/         # Performance and load tests
│   └── test_retrieval_latency.py
├── conftest.py          # Pytest fixtures and configuration
├── pytest.ini           # Pytest settings
└── requirements.txt     # Python test dependencies
```

## Setup

### Prerequisites

- Java 21+
- Python 3.11+
- Node.js 20+
- Docker and Docker Compose
- PostgreSQL, Redis, Kafka (started via docker compose)

### Install Dependencies

```bash
# Python test dependencies
pip install -r tests/requirements.txt

# End-to-end test dependencies
cd tests/end-to-end && npm install
```

## Running Tests

### All Tests

```bash
make test
```

### Unit Tests

```bash
# All unit tests
make test-unit

# Java only
make test-unit-java

# TypeScript only
make test-unit-typescript
```

### Integration Tests

Tests use Testcontainers to provision PostgreSQL, Kafka, and Redis automatically.

```bash
# All integration tests
make test-integration

# Java integration tests
make test-integration-java

# Python integration tests
make test-integration-python
```

**Features:**
- Full database schema with Flyway migrations
- PostgreSQL 16 Alpine container
- Redis 7 caching layer
- Kafka message queue
- Concurrent request handling

### Security Tests

Tests validate security controls including prompt injection detection, authorization, and tenant isolation.

```bash
# All security tests
make test-security

# Java security tests
make test-security-java

# Python security tests
make test-security-python
```

**Coverage:**
- SQL injection prevention
- Prompt injection detection
- XSS payload blocking
- Sensitive information filtering
- Cross-tenant isolation
- Authorization enforcement
- Rate limiting
- Concurrent modification protection

### End-to-End Tests

Playwright-based tests for complete user workflows.

```bash
# Run E2E tests headless
make test-e2e

# Run with visible browser
make test-e2e-headed

# Debug mode
cd tests/end-to-end && npx playwright test --debug

# Generate test code
cd tests/end-to-end && npx playwright codegen http://localhost:3000
```

**Coverage:**
- Login/authentication workflows
- Memory creation, retrieval, and deletion
- Semantic search
- Memory versioning and history
- Conflict detection and resolution
- Graph visualization
- Settings and privacy controls
- Error handling and edge cases

### Performance Tests

Load testing and latency analysis.

```bash
make test-performance
```

**Metrics:**
- P50, P95, P99 latency
- Throughput (requests/second)
- Cache hit vs miss latency
- Concurrent request handling
- Scalability degradation analysis

### Coverage Reports

```bash
# Generate all coverage reports
make coverage

# Java coverage
make coverage-java
# View: services/memory-core/target/site/jacoco/index.html

# Python coverage
make coverage-python
# View: htmlcov/index.html

# TypeScript coverage
make coverage-web
# View: apps/web/coverage/index.html
```

## CI/CD Pipelines

### Main Pipeline (.github/workflows/ci.yml)

Runs on push to main/develop and pull requests:

1. **Lint and Format** - ESLint, Checkstyle, Prettier
2. **Dependency Audit** - npm audit, OWASP Dependency Check
3. **Type Checking** - TypeScript, Mypy
4. **Unit Tests** - JUnit, Jest (parallel execution)
5. **Integration Tests** - Testcontainers (sequential)
6. **Docker Build** - Multi-service images
7. **Security Scanning** - OWASP, Trivy
8. **SBOM Generation** - CycloneDX

### Security Scan (.github/workflows/security-scan.yml)

Runs on schedule (weekly) and push:

1. **Static Analysis** - SonarQube, SpotBugs, PMD
2. **SAST** - Semgrep rules
3. **Dependency Scanning** - OWASP DC, Snyk
4. **Container Scanning** - Trivy
5. **Secret Scanning** - TruffleHog
6. **License Compliance** - Maven license plugin

### Deployment to Staging (.github/workflows/deploy-staging.yml)

Runs on push to develop:

1. Build and push Docker images
2. Deploy to staging environment
3. Run smoke tests
4. Verify service connectivity
5. Health checks

### Deployment to Production (.github/workflows/deploy-production.yml)

Runs on push to main (requires approval):

1. Request approval (manual gate)
2. Build and push Docker images
3. Create SBOM
4. Deploy with rolling updates (200% max, 100% min healthy)
5. Wait for stabilization
6. Health checks (30 retries, 10s each)
7. Rollback on failure
8. Post-deployment verification

## Test Environment Variables

```bash
# API Configuration
API_URL=http://localhost:8081/api
API_TOKEN=test-token
APP_URL=http://localhost:3000

# Database
POSTGRES_HOST=localhost
POSTGRES_PORT=5432
POSTGRES_DB=memorytrust_test
POSTGRES_USER=postgres
POSTGRES_PASSWORD=postgres

# Cache
REDIS_HOST=localhost
REDIS_PORT=6379

# Messaging
KAFKA_BOOTSTRAP_SERVERS=localhost:9092

# Deployment (staging/production)
STAGING_API_URL=https://staging.memorytrust.example.com/api
STAGING_DATABASE_URL=postgresql://...
STAGING_REDIS_URL=redis://...
STAGING_KAFKA_BOOTSTRAP_SERVERS=kafka-staging:9092
```

## Test Organization

### Integration Tests

**Location:** `tests/integration/`

**Java** (`MemoryIngestionIntegrationTest.java`):
- Memory ingestion workflow
- Retrieval and search
- Versioning and updates
- Kafka event processing
- Redis caching
- Concurrent operations

**Python** (`test_memory_ingestion.py`):
- API client tests
- Database persistence
- Cache validation
- Bulk operations
- Authorization checks

### Security Tests

**Location:** `tests/security/`

**Java** (`MemoryPoisoningTest.java`):
- Injection prevention (SQL, LDAP, XSS)
- Prompt injection detection
- Sensitive information filtering
- Authorization bypass prevention
- Tenant isolation
- Cross-user data leakage
- Rate limiting
- Concurrent modification protection

### End-to-End Tests

**Location:** `tests/end-to-end/`

**TypeScript** (`e2e.spec.ts`):
- Authentication flows
- Memory CRUD operations
- Semantic search
- Conflict resolution
- Graph visualization
- Settings management
- Error handling
- Mobile responsiveness

### Performance Tests

**Location:** `tests/performance/`

**Python** (`test_retrieval_latency.py`):
- Single memory retrieval latency
- Bulk retrieval latency
- Search latency
- Concurrent request latency
- Cache efficiency
- Throughput analysis
- Scalability testing

## Best Practices

### Writing Tests

1. **Clear Names** - Use descriptive test method names
   ```java
   void testMemoryIngestion() // ✗
   void shouldIngestMemorySuccessfully() // ✓
   ```

2. **AAA Pattern** - Arrange, Act, Assert
   ```java
   // Arrange
   Map<String, Object> memoryRequest = new HashMap<>();
   memoryRequest.put("content", "Test fact");
   
   // Act
   MvcResult result = mockMvc.perform(post("/api/memories")
       .contentType(MediaType.APPLICATION_JSON)
       .content(objectMapper.writeValueAsString(memoryRequest)))
       .andExpect(status().isCreated())
       .andReturn();
   
   // Assert
   assertThat(result.getResponse().getContentAsString())
       .contains("Test fact");
   ```

3. **Test Isolation** - Each test should be independent
   ```java
   @BeforeEach
   void resetState() {
       // Clean database before each test
   }
   ```

4. **Meaningful Assertions** - Don't just check boolean values
   ```java
   assertThat(response.getStatusCode()).isEqualTo(201); // ✓
   assertTrue(response.ok()); // ✗
   ```

### Performance Baselines

Target latencies for performance tests:

| Operation | P50 | P95 | P99 |
|-----------|-----|-----|-----|
| Single retrieval | <50ms | <100ms | <500ms |
| Search | <200ms | <500ms | <1000ms |
| Ingestion | <100ms | <300ms | <1000ms |
| List (10 items) | <100ms | <300ms | <500ms |

### Debugging Tests

```bash
# Java tests with debugging
cd services/memory-core && mvn test -Dmaven.surefire.debug

# Python tests with debugger
pytest tests/integration/ --pdb

# E2E tests with Playwright inspector
cd tests/end-to-end && npx playwright test --debug

# View E2E test report
cd tests/end-to-end && npx playwright show-report
```

## Troubleshooting

### Testcontainers Issues

```bash
# Check Docker socket
ls -la /var/run/docker.sock

# Enable Docker socket override
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
export TESTCONTAINERS_RYUK_DISABLED=false

# Disable Ryuk if needed (temporary workaround)
export TESTCONTAINERS_RYUK_DISABLED=true
```

### Database Connection Errors

```bash
# Verify PostgreSQL is running
docker compose ps

# Check database logs
docker compose logs postgres

# Manual connection test
psql -h localhost -U postgres -d memorytrust_test
```

### Flaky Tests

1. Increase timeouts in integration tests
2. Add retry logic for external service calls
3. Use `Thread.sleep()` for async operations (sparingly)
4. Check for proper cleanup in `@AfterEach` methods

## Contributing

When adding new tests:

1. Follow existing test structure and naming conventions
2. Add appropriate markers (`@Test`, `@DisplayName`)
3. Include fixture setup/teardown
4. Document complex test scenarios
5. Update this README with new test locations
6. Ensure all tests pass locally before submitting PR
7. Add appropriate `@Skip` for temporary issues

## References

- [Testcontainers Documentation](https://www.testcontainers.org/)
- [Playwright Documentation](https://playwright.dev/)
- [pytest Documentation](https://docs.pytest.org/)
- [JUnit 5 Documentation](https://junit.org/junit5/docs/current/user-guide/)
