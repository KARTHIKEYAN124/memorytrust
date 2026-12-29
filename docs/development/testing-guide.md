# MemoryTrust Testing Guide

## Overview

MemoryTrust uses a comprehensive testing strategy covering unit, integration, security, and end-to-end tests.

**Testing Pyramid**:
```
        /\
       /  \          E2E (5-10%)
      /────\
     /      \       Integration (20-30%)
    /────────\
   /          \     Unit (60-70%)
  /────────────\
```

**Goals**:
- >80% code coverage
- Fast feedback loops (<5 min for unit tests)
- Production-like integration tests
- Automated security scanning

## Unit Tests

### Test Structure

```java
@SpringBootTest(classes = MemoryCoreApplication.class)
@DataJpaTest
class MemoryServiceTest {
    
    @MockBean
    private MemoryRepository repository;
    
    @InjectMocks
    private MemoryService service;
    
    @Test
    void testCreateMemoryWithValidInput() {
        // Arrange
        Memory memory = new Memory();
        memory.setContent("Test content");
        memory.setStatus(Memory.MemoryStatus.CANDIDATE);
        
        when(repository.save(any())).thenReturn(memory);
        
        // Act
        Memory result = service.createMemory(memory);
        
        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getContent()).isEqualTo("Test content");
        verify(repository, times(1)).save(any());
    }
    
    @Test
    void testCreateMemoryWithNullContentThrows() {
        // Arrange
        Memory memory = new Memory();
        memory.setContent(null);
        
        // Act & Assert
        assertThrows(IllegalArgumentException.class, 
            () -> service.createMemory(memory));
    }
}
```

### Unit Test Commands

```bash
# Run all unit tests
docker compose exec memory-core ./gradlew test

# Run tests for specific class
docker compose exec memory-core ./gradlew test --tests "MemoryServiceTest"

# Run tests with specific method pattern
docker compose exec memory-core ./gradlew test --tests "*MemoryService*testCreate*"

# Run tests with coverage report
docker compose exec memory-core ./gradlew test jacocoTestReport

# View coverage report
open services/memory-core/build/reports/jacoco/test/html/index.html
```

### Best Practices

1. **AAA Pattern**: Arrange, Act, Assert
2. **One assertion per test** (or logically related assertions)
3. **Descriptive names**: `testCreateMemoryWithValidInput`, not `test1()`
4. **Mock external dependencies**: Database, APIs, caches
5. **Test edge cases**: null, empty, negative, too large
6. **Don't test framework code**: Trust Spring Boot testing

```java
// Bad
@Test
void test() {
    assertTrue(service.isValid("input"));
}

// Good
@Test
void testIsValidReturnsTrue WhenInputIsNotNull() {
    assertThat(service.isValid("input")).isTrue();
}
```

## Integration Tests

### Test Structure

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class MemoryIntegrationTest {
    
    @Container
    static GenericContainer<?> postgres = new GenericContainer<>("postgres:16")
        .withEnv("POSTGRES_PASSWORD", "test")
        .withExposedPorts(5432);
    
    @Autowired
    private TestRestTemplate restTemplate;
    
    @Autowired
    private MemoryRepository repository;
    
    @Test
    void testCreateMemoryEndToEnd() {
        // Arrange
        MemoryRequest request = new MemoryRequest();
        request.setContent("User prefers async/await");
        request.setCategory("PREFERENCE");
        
        // Act
        ResponseEntity<MemoryDTO> response = restTemplate.postForEntity(
            "/api/v1/memories", request, MemoryDTO.class);
        
        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().getId()).isNotNull();
        
        // Verify in database
        List<Memory> saved = repository.findAll();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getContent()).isEqualTo("User prefers async/await");
    }
}
```

### Testcontainers Setup

```java
@SpringBootTest
@Testcontainers
class IntegrationTestBase {
    
    // PostgreSQL with pgvector
    @Container
    static PostgreSQLContainer<?> postgres = 
        new PostgreSQLContainer<>("pgvector/pgvector:pg16")
            .withDatabaseName("testdb")
            .withUsername("test")
            .withPassword("test");
    
    // Redis
    @Container
    static GenericContainer<?> redis = 
        new GenericContainer<>("redis:7-alpine")
            .withExposedPorts(6379);
    
    // Kafka
    @Container
    static GenericContainer<?> kafka =
        new GenericContainer<>("confluentinc/cp-kafka:7.6.0")
            .withEnv("KAFKA_BROKER_ID", "1")
            .withEnv("KAFKA_ZOOKEEPER_CONNECT", "zookeeper:2181")
            .withExposedPorts(9092);
    
    static {
        postgres.start();
        redis.start();
        kafka.start();
    }
}
```

### Integration Test Commands

```bash
# Run integration tests
docker compose exec memory-core ./gradlew integrationTest

# Run specific integration test class
docker compose exec memory-core ./gradlew integrationTest --tests "MemoryIntegrationTest"

# Run tests with network connectivity (uses actual containers)
docker compose exec memory-core ./gradlew integrationTest --no-build
```

### Testing with Real Services

```bash
# Start minimal services
docker compose -f docker-compose.test.yml up -d

# Run tests that connect to actual services
docker compose exec memory-core ./gradlew test -DuseRealServices=true

# Clean up
docker compose -f docker-compose.test.yml down
```

## Security Testing

### OWASP Dependency Check

```bash
# Scan dependencies for known vulnerabilities
docker compose exec memory-core ./gradlew dependencyCheck

# View report
open services/memory-core/build/reports/dependency-check-report.html
```

### SQL Injection Testing

```java
@Test
void testMemorySearchIsNotVulnerableToSQLInjection() {
    // Arrange
    String maliciousQuery = "'; DROP TABLE memories; --";
    
    // Act
    List<Memory> results = repository.search(maliciousQuery);
    
    // Assert
    // If parameterized query used, table still exists
    List<Memory> allMemories = repository.findAll();
    assertThat(allMemories).isNotEmpty();  // Table not dropped
}
```

### XSS Prevention Testing

```java
@Test
void testMemoryContentIsProperlyEscaped() {
    // Arrange
    Memory memory = new Memory();
    memory.setContent("<script>alert('xss')</script>");
    
    // Act
    Memory saved = repository.save(memory);
    MemoryDTO dto = new MemoryDTO(saved);
    
    // Assert
    // Content should be escaped or unmodified
    assertThat(dto.getContent()).doesNotContain("<script>");
}
```

### Authentication Testing

```java
@Test
void testUnauthorizedAccessReturnsForbidden() {
    // Arrange - no authentication token
    
    // Act
    ResponseEntity<Void> response = restTemplate.getForEntity(
        "/api/v1/memories", Void.class);
    
    // Assert
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
}

@Test
void testInvalidTokenReturnsForbidden() {
    // Arrange
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer invalid_token");
    HttpEntity<Void> entity = new HttpEntity<>(headers);
    
    // Act
    ResponseEntity<Void> response = restTemplate.exchange(
        "/api/v1/memories", HttpMethod.GET, entity, Void.class);
    
    // Assert
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
}
```

### Authorization Testing

```java
@Test
@WithMockUser(username = "user@example.com", roles = "VIEWER")
void testViewerCannotDeleteMemory() {
    // Arrange
    Memory memory = repository.save(createTestMemory());
    
    // Act & Assert
    assertThrows(AccessDeniedException.class,
        () -> service.deleteMemory(memory.getId()));
}

@Test
@WithMockUser(username = "user@example.com", roles = "ADMIN")
void testAdminCanDeleteMemory() {
    // Arrange
    Memory memory = repository.save(createTestMemory());
    
    // Act
    service.deleteMemory(memory.getId());
    
    // Assert
    assertThat(repository.findById(memory.getId())).isEmpty();
}
```

### Security Test Commands

```bash
# Run all security tests
docker compose exec memory-core ./gradlew securityTest

# Run OWASP dependency check
docker compose exec memory-core ./gradlew dependencyCheck

# Run SonarQube analysis
docker compose exec memory-core ./gradlew sonarqube

# Check for hardcoded secrets
docker compose exec memory-core ./gradlew detect
```

## End-to-End Testing

### E2E Test Structure

```javascript
// tests/e2e/memories.test.ts
describe('Memory Management E2E', () => {
  
  before(() => {
    // Setup: Create test user, login
    cy.visit('http://localhost:3000/login');
    cy.get('input[name="email"]').type('test@example.com');
    cy.get('input[name="password"]').type('password');
    cy.get('button[type="submit"]').click();
    cy.url().should('include', '/dashboard');
  });
  
  it('should create a new memory', () => {
    // Navigate to create
    cy.get('button[aria-label="Create Memory"]').click();
    
    // Fill form
    cy.get('textarea[name="content"]').type('User prefers async/await');
    cy.get('select[name="category"]').select('PREFERENCE');
    cy.get('select[name="trust_level"]').select('HIGH');
    
    // Submit
    cy.get('form button[type="submit"]').click();
    
    // Verify
    cy.get('[data-testid="success-message"]').should('be.visible');
    cy.get('[data-testid="memory-id"]').should('exist');
  });
  
  it('should search memories', () => {
    // Navigate to search
    cy.get('[data-testid="search-box"]').type('async/await');
    cy.get('button[aria-label="Search"]').click();
    
    // Verify results
    cy.get('[data-testid="search-results"]').should('have.length.greaterThan', 0);
    cy.get('[data-testid="search-result-0"]').should('contain', 'async/await');
  });
  
  it('should detect conflicts', () => {
    // Create conflicting memory
    cy.get('button[aria-label="Create Memory"]').click();
    cy.get('textarea[name="content"]').type('User prefers callbacks');
    cy.get('select[name="category"]').select('PREFERENCE');
    cy.get('form button[type="submit"]').click();
    
    // Navigate to conflicts
    cy.get('[data-testid="nav-conflicts"]').click();
    
    // Verify conflict displayed
    cy.get('[data-testid="conflict-item"]').should('have.length.greaterThan', 0);
    cy.get('[data-testid="conflict-status"]').should('contain', 'CONFLICTING');
  });
  
  after(() => {
    // Cleanup
    cy.logout();
  });
});
```

### E2E Test Commands

```bash
# Run all E2E tests
docker compose exec web npm run test:e2e

# Run specific test file
docker compose exec web npm run test:e2e -- --spec "tests/e2e/memories.test.ts"

# Run with UI (interactive mode)
docker compose exec web npm run test:e2e:ui

# Run headless
docker compose exec web npm run test:e2e:headless

# Generate report
docker compose exec web npm run test:e2e:report
```

## Performance Testing

### Load Testing with k6

```javascript
// tests/performance/load-test.js
import http from 'k6/http';
import { check, sleep } from 'k6';

export let options = {
  stages: [
    { duration: '30s', target: 10 },   // Ramp up to 10 users
    { duration: '1m', target: 50 },    // Ramp up to 50 users
    { duration: '1m', target: 100 },   // Ramp up to 100 users
    { duration: '30s', target: 0 },    // Ramp down
  ],
  thresholds: {
    http_req_duration: ['p(95)<500', 'p(99)<1000'],
    http_req_failed: ['rate<0.1'],
  },
};

export default function () {
  // Create memory
  let createRes = http.post(
    'http://localhost:8080/api/v1/memories',
    JSON.stringify({
      content: 'Test memory ' + __VU + '_' + __ITER,
      category: 'GENERAL',
    }),
    {
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer ' + __ENV.TOKEN,
      },
    }
  );
  
  check(createRes, {
    'create returned 201': (r) => r.status === 201,
    'response time < 500ms': (r) => r.timings.duration < 500,
  });
  
  sleep(1);
  
  // Search memories
  let searchRes = http.post(
    'http://localhost:8080/api/v1/memories/search',
    JSON.stringify({
      query: 'test memory',
      limit: 10,
    }),
    {
      headers: {
        'Authorization': 'Bearer ' + __ENV.TOKEN,
      },
    }
  );
  
  check(searchRes, {
    'search returned 200': (r) => r.status === 200,
    'response time < 1000ms': (r) => r.timings.duration < 1000,
  });
  
  sleep(1);
}
```

```bash
# Run load test
docker compose exec k6 k6 run tests/performance/load-test.js

# Run with custom options
docker compose exec k6 k6 run -e TOKEN=$TOKEN tests/performance/load-test.js

# Generate report
docker compose exec k6 k6 run --out json=results.json tests/performance/load-test.js
```

## Test Coverage

### Generate Coverage Report

```bash
# Java coverage
docker compose exec memory-core ./gradlew jacocoTestReport
docker compose exec memory-core ./gradlew jacocoTestReportAggregation

# Python coverage
docker compose exec ai-engine pytest --cov=app --cov-report=html

# Frontend coverage
docker compose exec web npm run test:coverage

# View reports
open services/memory-core/build/reports/jacoco/test/html/index.html
open services/ai-engine/htmlcov/index.html
open apps/web/coverage/index.html
```

### Coverage Goals

```
Target Coverage by Component:
- Entity/Model classes: 60% (mostly getters/setters)
- Service layer: 90% (business logic)
- Repository layer: 70% (mostly queries)
- Controller layer: 80% (request/response handling)
- Utility classes: 95% (pure functions)
- Overall target: 80%
```

## Continuous Integration

### GitHub Actions Workflow

```yaml
name: Tests

on: [push, pull_request]

jobs:
  test:
    runs-on: ubuntu-latest
    
    services:
      postgres:
        image: pgvector/pgvector:pg16
        env:
          POSTGRES_PASSWORD: test
        options: >-
          --health-cmd pg_isready
          --health-interval 10s
      
      redis:
        image: redis:7
        options: >-
          --health-cmd "redis-cli ping"
          --health-interval 10s
    
    steps:
      - uses: actions/checkout@v3
      
      - name: Set up Java
        uses: actions/setup-java@v3
        with:
          java-version: 21
      
      - name: Run unit tests
        run: |
          cd services/memory-core
          ./gradlew test
      
      - name: Run integration tests
        run: |
          cd services/memory-core
          ./gradlew integrationTest
      
      - name: Run security tests
        run: |
          cd services/memory-core
          ./gradlew securityTest
      
      - name: Upload coverage
        uses: codecov/codecov-action@v3
        with:
          files: ./coverage.xml
  
  lint:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v3
      - name: Check formatting
        run: ./gradlew spotlessCheck
      - name: Run linter
        run: ./gradlew lint
```

## Debugging Tests

### Debug Mode

```bash
# Run test with debug output
docker compose exec memory-core ./gradlew test --debug

# Run with log level DEBUG
docker compose exec memory-core ./gradlew test -i

# Run single test with verbose output
docker compose exec memory-core ./gradlew test --tests "*MemoryService*testCreate*" -i
```

### Interactive Debugging

```bash
# Java Debug Wire Protocol (JDWP)
# Add to build.gradle:
# jvmArgs = ['-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=5005']

docker compose exec memory-core ./gradlew test
# In IDE: Remote Debug → host: localhost, port: 5005
# IDE will connect and pause at breakpoints
```

## Test Data Management

### Database Fixtures

```java
@DataSet(value = "data/memories.yml")
@DataSet(value = "data/users.yml")
class MemoryRepositoryTest {
    // Tests run with predefined data from YAML files
}
```

### Test Data Factory

```java
class TestDataFactory {
    
    public static Memory createTestMemory() {
        Memory memory = new Memory();
        memory.setContent("Test content");
        memory.setStatus(Memory.MemoryStatus.ACTIVE);
        memory.setTrustLevel(Memory.MemoryTrustLevel.HIGH);
        return memory;
    }
    
    public static MemoryRequest createTestMemoryRequest() {
        MemoryRequest request = new MemoryRequest();
        request.setContent("Test content");
        request.setCategory("GENERAL");
        return request;
    }
}
```

## References

- [JUnit 5 Documentation](https://junit.org/junit5/docs/current/user-guide/)
- [Testcontainers Documentation](https://www.testcontainers.org/)
- [Cypress Documentation](https://docs.cypress.io/)
- [k6 Documentation](https://k6.io/docs/)

## Related Documentation

- [Contributing Guide](../../CONTRIBUTING.md)
- [Development Guide](../../CLAUDE.md)
