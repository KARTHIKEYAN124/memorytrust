# ADR-005: Multi-Tenancy Approach

**Date**: 2026-12-29  
**Status**: Accepted  
**Affects**: Database schema, authorization, isolation, scalability

## Context

MemoryTrust serves multiple organizations and users. We need to decide:

1. **Isolation level**: Share database or separate databases per tenant?
2. **Authorization model**: Row-level security or application logic?
3. **Data co-location**: Acceptable to store org A and org B in same tables?
4. **Noisy neighbor problem**: Can one tenant's queries impact others?
5. **Compliance**: Can shared infrastructure meet regulatory requirements?

Options evaluated:
1. **Database-per-tenant**: Complete isolation, high ops overhead
2. **Schema-per-tenant**: Schema isolation, moderate ops overhead
3. **Row-level security**: Shared schema, trust application logic
4. **Hybrid**: RLS with optional separate DB for high-value customers

## Decision

We use **Row-Level Security (RLS) with PostgreSQL** for multi-tenancy:

- Single PostgreSQL database for all tenants
- Single schema for all memories
- PostgreSQL RLS policies enforce tenant boundaries at database layer
- Application layer also validates tenant context (defense in depth)
- Schema versioning shared (all tenants get new features simultaneously)
- Future option: Separate database per high-value customer (sharding)

## Consequences

### Positive
- **Operational Simplicity**: Single database to backup, monitor, patch
- **Resource Efficiency**: Shared infrastructure, lower costs
- **Fast Onboarding**: New tenant auto-provisioned in existing database
- **Consistency**: All tenants get features/fixes on same schedule
- **Noisy Neighbor Mitigation**: Query resource limits, rate limiting per tenant
- **Data Security**: RLS enforced at database layer (not just app logic)
- **Compliance**: Supports SOC 2, HIPAA with proper configuration
- **Cost Scaling**: Linear cost with number of tenants (no exponential DB overhead)

### Negative
- **Single Point of Failure**: One database issue affects all tenants
- **Performance Noise**: Heavy query from one tenant impacts others
- **Regulatory Separation**: Some orgs require dedicated infrastructure
- **Data Locality**: Cannot guarantee geo-isolation without geo-distributed DB
- **RLS Complexity**: Row-level security rules can become complex
- **Debugging**: Easier to debug separate databases than trace RLS denials
- **Scaling Ceiling**: Single database has limits (scales to ~1 million tenants in practice)

### Mitigation Strategies

**Single Point of Failure**:
- Read replicas for read-heavy workloads
- Automated backups with recovery testing
- High-availability setup (primary + standby)
- Monitoring and alerting for failures

**Performance Noise**:
- Query timeout limits per tenant
- Resource limits via PostgreSQL roles
- Connection pooling with per-tenant limits
- Separate read replicas for analytics queries

**Regulatory Requirements**:
- Database-per-customer available for premium tier
- VPC isolation and network controls
- Encryption both in transit and at rest
- Dedicated backups per customer if needed

**Scaling**:
- Monitor query patterns continuously
- Plan for database sharding at 10M+ memories
- Partitioning by workspace_id when needed

## Implementation Details

### PostgreSQL Row-Level Security

```sql
-- Enable RLS on all tenant-aware tables
ALTER TABLE memories ENABLE ROW LEVEL SECURITY;
ALTER TABLE memory_versions ENABLE ROW LEVEL SECURITY;
ALTER TABLE provenance_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE security_incidents ENABLE ROW LEVEL SECURITY;

-- Create policy: users can only see their own workspace memories
CREATE POLICY workspace_isolation ON memories
    USING (workspace_id = current_setting('app.workspace_id')::bigint)
    WITH CHECK (workspace_id = current_setting('app.workspace_id')::bigint);

-- Similar for other tables
CREATE POLICY workspace_isolation ON memory_versions
    USING (memory_id IN (
        SELECT id FROM memories 
        WHERE workspace_id = current_setting('app.workspace_id')::bigint
    ));

CREATE POLICY workspace_isolation ON provenance_events
    USING (memory_id IN (
        SELECT id FROM memories 
        WHERE workspace_id = current_setting('app.workspace_id')::bigint
    ));
```

### Setting Tenant Context

```java
@Component
public class TenantInterceptor extends HandlerInterceptorAdapter {
    
    @Autowired
    private TenantService tenantService;
    
    @Override
    public boolean preHandle(HttpServletRequest request, 
                            HttpServletResponse response, 
                            Object handler) throws Exception {
        
        // Extract tenant context from authentication
        String userEmail = SecurityContextHolder.getContext()
            .getAuthentication().getName();
        
        User user = userService.findByEmail(userEmail);
        Workspace workspace = user.getWorkspace();
        
        // Store in context for entire request
        TenantContext.setWorkspaceId(workspace.getId());
        
        return true;
    }
    
    @Override
    public void afterCompletion(HttpServletRequest request, 
                                HttpServletResponse response, 
                                Object handler, Exception ex) 
            throws Exception {
        
        // Clear context after request
        TenantContext.clear();
    }
}

public class TenantContext {
    private static final ThreadLocal<Long> workspaceId = new ThreadLocal<>();
    
    public static void setWorkspaceId(Long id) {
        workspaceId.set(id);
    }
    
    public static Long getWorkspaceId() {
        Long id = workspaceId.get();
        if (id == null) {
            throw new SecurityException("Tenant context not set");
        }
        return id;
    }
    
    public static void clear() {
        workspaceId.remove();
    }
}
```

### Kafka Configuration for Multi-Tenancy

```yaml
# Topic key uses workspace_id for partitioning
topics:
  memory_events:
    partitions: 20          # 20 partitions
    key_strategy: workspace_id  # Events grouped by tenant
```

```java
// Producer uses workspace_id as key
eventPublisher.publishMemoryCreated(memory.getWorkspace().getId(), event);

// Consumer partitions by workspace_id
// Partition 0: workspace_id % 20 == 0
// Partition 1: workspace_id % 20 == 1
// etc.
```

### Database Roles and Connection Pooling

```sql
-- Create per-workspace role with limited permissions
CREATE ROLE workspace_12345_app WITH LOGIN;
GRANT CONNECT ON DATABASE memorytrust TO workspace_12345_app;
GRANT USAGE ON SCHEMA public TO workspace_12345_app;
GRANT SELECT ON memories TO workspace_12345_app;

-- Cannot select all rows; RLS policies filter them
SELECT * FROM memories;  -- Returns only workspace 12345 memories
```

### Authorization Matrix

```
        | CREATE | READ | UPDATE | DELETE | ADMIN |
--------|--------|------|--------|--------|-------|
Owner   |   ✓    |  ✓   |   ✓    |   ✓    |   ✓   |
Agent   |   ✓    |  ✓   |   -    |   -    |   -   |
Member  |   ✓    |  ✓   |   -    |   -    |   -   |
Viewer  |   -    |  ✓   |   -    |   -    |   -   |
Auditor |   -    |  ✓   |   -    |   -    |   -   |
Admin   |   ✓    |  ✓   |   ✓    |   ✓    |   ✓   |
```

### Application-Layer Verification

Even though RLS enforces isolation at database, application layer double-checks:

```java
@Service
public class MemoryService {
    
    public Memory getMemory(Long memoryId) {
        Memory memory = repository.findById(memoryId)
            .orElseThrow(NotFoundException::new);
        
        // Double-check: verify memory belongs to current tenant
        if (!memory.getWorkspace().getId().equals(TenantContext.getWorkspaceId())) {
            throw new UnauthorizedException("Memory belongs to different workspace");
        }
        
        return memory;
    }
    
    @PreAuthorize("hasRole('ADMIN') or @memoryService.isOwner(#memory, authentication)")
    public void deleteMemory(Memory memory) {
        // Further authorization check
        // ...
    }
}
```

### Workspace and Organization Structure

```sql
-- Organizations (top level)
CREATE TABLE organizations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(100) NOT NULL UNIQUE,
    plan VARCHAR(50) NOT NULL,  -- free, pro, enterprise
    created_at TIMESTAMP NOT NULL
);

-- Workspaces (tenant unit, one per organization)
CREATE TABLE workspaces (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_org FOREIGN KEY (organization_id) 
        REFERENCES organizations(id)
);

-- Users in workspaces
CREATE TABLE workspace_users (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role role_type NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_workspace FOREIGN KEY (workspace_id) 
        REFERENCES workspaces(id),
    CONSTRAINT fk_user FOREIGN KEY (user_id) 
        REFERENCES users(id)
);

-- Memories linked to workspace (not user)
CREATE TABLE memories (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL,  -- Tenant key
    agent_id VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    -- ... other fields
    CONSTRAINT fk_workspace FOREIGN KEY (workspace_id) 
        REFERENCES workspaces(id)
);
```

### Query Example

```java
// User in workspace 100 queries memories
TenantContext.setWorkspaceId(100L);

List<Memory> memories = repository.findByStatus(MemoryStatus.ACTIVE);
// Generated SQL:
// SELECT * FROM memories 
// WHERE status = 'ACTIVE' 
//   AND workspace_id = 100  -- RLS policy added automatically
```

### Audit Trail with Tenant Awareness

```sql
-- Audit events include workspace_id for filtering
CREATE TABLE audit_events (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    resource_type VARCHAR(50) NOT NULL,
    resource_id BIGINT NOT NULL,
    details JSONB NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_workspace FOREIGN KEY (workspace_id) 
        REFERENCES workspaces(id)
);

-- Policy for audit events
CREATE POLICY workspace_isolation ON audit_events
    USING (workspace_id = current_setting('app.workspace_id')::bigint);
```

### Rate Limiting per Tenant

```java
@Component
public class RateLimitingInterceptor {
    
    @Autowired
    private RedisTemplate<String, String> redis;
    
    public boolean checkRateLimit(Long workspaceId, String endpoint) {
        String key = "rate_limit:" + workspaceId + ":" + endpoint;
        Long count = redis.opsForValue().increment(key);
        
        if (count == 1) {
            // First request in window, set expiration
            redis.expire(key, Duration.ofMinutes(1));
        }
        
        // 1000 requests per minute per workspace
        return count <= 1000;
    }
}
```

## Migration Path from Single-Tenant

If starting with single-tenant, migrate to multi-tenant:

```
Phase 1: Add workspace_id to all tables
Phase 2: Enable RLS (initially set to allow all)
Phase 3: Migrate existing data to workspace 1
Phase 4: Enable strict RLS policies
Phase 5: Onboard new tenants
```

## Future Scaling

If database reaches capacity:

```
Current: Single PostgreSQL database (supports ~1M tenants)
        ↓
Next: Read replicas (read-heavy analytics)
        ↓
Next: Sharding by workspace_id (partition >10M memories)
        ↓
Next: Database-per-tier (free tier separate from enterprise)
        ↓
Next: Database-per-customer (highest tier gets dedicated DB)
```

## Compliance Considerations

**GDPR**: 
- Data residency: Configure database region per org requirement
- Data deletion: Workspace deletion cascades to all memories
- Access logs: Audit trail shows who accessed what data

**HIPAA**:
- Encryption at rest: Enable PostgreSQL encryption
- Encryption in transit: TLS 1.3 for all connections
- Access controls: RLS + RBAC
- Audit logging: Complete trail of all operations

**SOC 2**:
- Separation of duties: Different roles in audit
- Change management: Version control for schema changes
- Monitoring: Continuous monitoring of access

## References

- PostgreSQL Row-Level Security: https://www.postgresql.org/docs/current/ddl-rowsecurity.html
- Multi-Tenancy with RLS: https://www.citusdata.com/blog/2018/02/02/multi-tenancy-row-level-security/
- OWASP Multi-Tenancy: https://owasp.org/www-community/attacks/Insecure_Direct_Object_References

## Related ADRs

- ADR-001: PostgreSQL as source of truth
- ADR-003: Kafka for durability
