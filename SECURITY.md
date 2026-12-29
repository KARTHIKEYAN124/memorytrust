# MemoryTrust Security Architecture

## Overview

MemoryTrust implements defense-in-depth security across memory ingestion, storage, retrieval, and deletion. All security controls must work together; no single layer is sufficient.

## Threat Model (STRIDE)

### Spoofing

**Threat**: Attacker claims to be another user or agent.

**Controls**:
- OIDC-based authentication with proof of possession
- Short-lived JWT access tokens (15 minutes)
- Refresh tokens stored in HTTP-only cookies
- API key rotation with immutable audit trail
- Multi-factor authentication available
- Device fingerprinting for anomaly detection

### Tampering

**Threat**: Attacker modifies memory content, metadata, or trust scores.

**Controls**:
- Database constraints enforcing data type invariants
- Transactional versioning preventing mid-operation inconsistency
- Cryptographic signatures on critical records
- Immutable audit logs
- PostgreSQL constraints and check conditions
- Optimistic locking on memory updates
- Digital signatures on exported data

### Repudiation

**Threat**: User denies performing an action (e.g., "I didn't delete that memory").

**Controls**:
- Complete audit trail with timestamps
- User ID and agent ID recorded with every operation
- Correlation IDs for tracing actions
- Deletion requests require approval and evidence
- Audit events persisted before operation confirmation
- Tamper-evident logging with append-only storage

### Information Disclosure

**Threat**: Unauthorized access to sensitive memories.

**Controls**:
- Authentication required for all API endpoints
- Row-level security enforcing tenant isolation
- Authorization checks before memory retrieval
- Attribute-based memory permissions
- Sensitive memory marked and redacted in logs
- TLS 1.3 for all network communication
- Encryption at rest for sensitive columns
- API responses filtered per user permissions
- No sensitive data in error messages

### Denial of Service

**Threat**: Attacker overwhelms the system or specific features.

**Controls**:
- Rate limiting per user/agent/API key
- Request timeout enforcement
- Query complexity analysis
- Memory ingestion throttling
- Repair workflow concurrency limits
- Database connection pooling
- Kafka partition limits
- Load balancer circuit breakers
- DDoS mitigation at infrastructure layer

### Elevation of Privilege

**Threat**: Attacker gains unauthorized permissions or escalates from agent to admin.

**Controls**:
- Principle of least privilege for all roles
- API key scopes limiting available operations
- Admin operations require multi-factor authentication
- Separate database credentials per service
- No hardcoded credentials or API keys
- Regular access reviews
- Automatic permission expiry
- Audit events for all privilege changes

## Memory Security

### Ingestion Pipeline

```
Input → Normalize → Validate → Detect Sensitive → Extract → Classify
         ↓
      Assign Provenance → Detect Duplicates → Screen Security → Persist
         ↓
      Publish Events → Index → Done
```

**Security Checks**:

1. **Input Validation**: Schema validation, type checking, size limits
2. **Sensitive Detection**: PII, credentials, secrets (regex + ML models)
3. **Provenance Assignment**: Source verification, timestamp validation
4. **Duplicate Detection**: Exact matches, semantic similarity, deduplication
5. **Security Screening**: Prompt injection detection, malicious instruction detection
6. **Contradiction Check**: Compare with existing memories
7. **Source Authorization**: Verify agent/user has permission to create memory
8. **Quota Check**: Ensure within storage and rate limits

### Storage Security

**PostgreSQL**:
- Encryption at rest for sensitive columns
- Row-level security (RLS) for tenant isolation
- Foreign key constraints enforce referential integrity
- Check constraints enforce valid memory states
- Unique constraints prevent duplicates
- Indexes on authorization columns
- Soft deletes only where appropriate
- Hard deletion with verification

**pgvector**:
- Embeddings stored in vector column
- L2 distance-based similarity queries
- Access controls: only authorized users can query
- Embeddings regenerated on memory modification
- Old embeddings deleted with memory versions

**Redis Cache**:
- Cache entries expire (default 1 hour)
- Sensitive data not cached
- Cache invalidation on memory modification
- Access controls to Redis cluster (private network)
- No persistence for sensitive data

### Retrieval Security

```
Query → Authenticate → Authorize → Semantic Retrieve → Keyword Retrieve
        ↓
     Graph Retrieve → Temporal Filter → Quarantine Filter → Trust Assess
        ↓
     Rerank → Redact → Audit Log → Return
```

**Authorization Layers**:

1. **User Authentication**: Valid JWT or API key
2. **Agent Permissions**: Agent authorized for user's memories
3. **Memory Permissions**: Memory allows this operation
4. **Temporal Validity**: Memory not expired or superseded
5. **Quarantine Status**: Memory not quarantined for security review
6. **Sensitivity Level**: User has sufficient privilege for sensitive memory

**Retrieval Filtering**:
- Results filtered by authorization before returning
- Sensitive memory redacted
- Trust scores reflected in ranking but not authorization
- Low-trust memories retrieved but marked
- Contradictory memories retrieved with conflict indicators

### Deletion Security

**Workflow**:
```
Deletion Request → Authenticate → Authorize → Verify Scope
        ↓
   Restrict Retrieval → Find Primary Records → Find Versions → Find Vectors
        ↓
   Find Embeddings → Find Relationships → Find Derived → Invalidate Caches
        ↓
   Process Deletion → Verify All Stores → Record Evidence
```

**Deletion Verification**:
- Primary record hard-deleted from database
- All versions deleted
- Vector embeddings deleted
- Graph relationships removed
- Cache entries invalidated
- Audit events preserved (deletion is auditable)
- Backups handled per retention policy

**Remaining Limitations**:
- Backups may retain data beyond point-in-time
- External systems (Slack, email) may have cached data
- Kafka event logs may contain references (if encrypted, only references remain)

## Prompt Injection Defense

### Detection Strategies

1. **Deterministic Checks**:
   - Look for common injection patterns (XML tags, role instructions, code blocks)
   - Detect instruction keywords ("ignore previous", "disregard", "system message")
   - Check for newline-separated instructions

2. **Semantic Analysis**:
   - LLM-based classification of suspicious instructions
   - Compare intent with memory type (procedure vs. preference)
   - Detect misalignment between source and content

3. **Context Analysis**:
   - Unexpected instructions for a preference memory
   - Instructions contradicting user's established practices
   - References to non-existent system components

### Response

**Low Risk**: Accept with standard logging
**Medium Risk**: Accept but mark CONTESTED, trigger verification
**High Risk**: Quarantine, create security incident, notify admin

## Authorization Model

### Roles

- **Owner**: User who created the memory, full control
- **Authorized Agent**: Agent with explicit permission to access
- **Admin**: Organization administrator
- **Auditor**: Read-only access to audit logs
- **System**: Internal service account for migrations

### Memory Permissions

```
Owner permissions: READ, UPDATE, DELETE, SHARE, EXPORT
Agent permissions: READ (with temporal filtering)
Authorized users: READ (with filtering)
Public memories: READ (if explicitly marked)
Default: DENY (least privilege)
```

### Attribute-Based Access Control

Memory access controlled by combination of:
- User identity and role
- Agent identity and permissions
- Memory sensitivity level
- Memory status (ACTIVE, QUARANTINED, DELETED)
- Temporal validity (not expired)
- Organization policies

## Attack Scenarios

### Scenario 1: Cross-Tenant Leakage

**Attack**: Modify tenant ID in query to access another tenant's memories.

**Defense**:
- Row-level security enforces tenant isolation at database level
- Application-layer checks verify tenant context before every query
- Audit events flag unexpected tenant access attempts
- API responses cannot cross tenant boundaries

### Scenario 2: Permission Bypass via API Key

**Attack**: Create unlimited API keys to bypass rate limits.

**Defense**:
- API key creation requires organization admin approval
- Each key has specific, limited scope
- Rate limits per API key with exponential backoff
- Unused keys expire after 90 days
- Key rotation logged and audited

### Scenario 3: Memory Poisoning via Derived Memories

**Attack**: Inject false information into source memories to poison derived memories.

**Defense**:
- All derived memories tracked via DERIVED_FROM relationships
- Derived memory creation requires source verification
- Repair engine detects when source memory changes
- Automatic revalidation of dependent memories
- Audit trail shows derivation chain

### Scenario 4: Deletion Evasion

**Attack**: Restore deleted memory from backup to circumvent deletion.

**Defense**:
- Deletion requests stored with authorizer and reason
- Restoration requires new authorization
- Audit events log all restore attempts
- Technical safeguards prevent silent restoration
- Backups encrypted with keys separate from operational keys

## Data Classification

### Public
- General product information
- Public documentation
- Anonymized research data

### Internal
- System logs
- Configuration
- Performance metrics

### Confidential
- User account information
- API keys
- Authentication tokens
- Personal memories
- Payment information

### Restricted
- Deleted memories
- Private deletion evidence
- Security incident details
- Cryptographic keys

## Network Security

### Internal
- PostgreSQL: Private internal network only
- Redis: Private internal network only
- Kafka: Private with authentication
- Neo4j: Private internal network only
- Services communicate over private network

### External
- API Gateway: TLS 1.3 only
- Frontend: HTTPS only
- SDK connections: HTTPS with certificate pinning optional
- Webhooks: HMAC signature verification required

## Secrets Management

### Never Store
- Database passwords in code or logs
- API keys in configuration files
- JWT secrets in git repositories
- Encryption keys hardcoded

### Storage
- Use managed secrets service (AWS Secrets Manager, HashiCorp Vault)
- Short-lived credentials from STS
- Environment-variable injection at runtime
- Separate secrets per environment

### Rotation
- Automatic rotation on schedule
- Immediate rotation on compromise
- Graceful handling during rotation
- Audit events for all rotations

## Cryptography

### In Transit
- TLS 1.3 minimum
- Strong cipher suites only
- Perfect forward secrecy required
- Certificate pinning for critical connections

### At Rest
- Sensitive columns: AES-256-GCM
- Encryption keys managed separately
- Different keys per environment
- Key rotation policy (annual minimum)

### Hashing
- Passwords: bcrypt with min cost 12
- API keys: SHA-256 for storage
- File integrity: BLAKE2

## Compliance Considerations

**Note**: MemoryTrust does not provide automatic compliance but supports compliance implementation.

- **GDPR**: Support for user data export and deletion
- **CCPA**: Right to deletion, data minimization
- **HIPAA**: Encryption, audit logging (requires additional configuration)
- **SOC 2**: Audit trails, access controls, incident response

## Incident Response

### Detection
- Automated alerts for suspicious patterns
- Failed authentication spikes
- Unauthorized memory access attempts
- Unusual data volumes
- Quota violations

### Containment
- Quarantine affected memories
- Restrict user/agent access
- Isolate database if necessary
- Preserve forensic evidence

### Remediation
- Root cause analysis
- Patch/fix deployment
- Memory repair if applicable
- Communication with affected users

### Recovery
- Restore from verified backup
- Revalidate memory integrity
- Resume normal operations
- Document lessons learned

## Security Checklist

Before production deployment:

- [ ] All secrets in managed store
- [ ] TLS certificates valid
- [ ] Row-level security enabled
- [ ] Rate limiting configured
- [ ] Audit logging enabled
- [ ] Sensitive redaction rules active
- [ ] Admin MFA required
- [ ] API key rotation policy set
- [ ] Backup encryption verified
- [ ] Incident response plan documented
- [ ] Security headers configured
- [ ] CORS properly restricted
- [ ] Input validation complete
- [ ] Output encoding applied
- [ ] Dependency vulnerabilities resolved
- [ ] Penetration testing scheduled
- [ ] Security training completed
- [ ] Monitoring alerts active
- [ ] Log aggregation configured
- [ ] Disaster recovery tested

## References

- OWASP Top 10 for LLM Applications
- NIST Cybersecurity Framework
- CWE Top 25 Most Dangerous Software Weaknesses
- STRIDE Threat Modeling
- Zero Trust Architecture principles
