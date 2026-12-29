# MemoryTrust Threat Model

## STRIDE Analysis

### Spoofing (Identity)

**Threat**: Attacker impersonates a legitimate user, agent, or service.

#### Threat Scenarios

1. **User Spoofing**: Attacker obtains JWT token and accesses other user's memories
2. **Agent Spoofing**: Malicious agent uses credentials to access unauthorized memories
3. **Service Spoofing**: Attacker intercepts service-to-service communication
4. **API Key Compromise**: Leaked API key used by attacker

#### Controls

| Control | Type | Implementation |
|---------|------|-----------------|
| OIDC Authentication | Preventive | OAuth 2.0 with proof of possession |
| Multi-Factor Authentication | Preventive | TOTP or hardware key required |
| Short-Lived Tokens | Preventive | JWT expiry 15 minutes, refresh token 30 days |
| Token Rotation | Preventive | Automatic refresh before expiry |
| API Key Scoping | Preventive | Keys limited to specific actions |
| Rate Limiting | Detective | Detect unusual token usage patterns |
| Audit Logging | Detective | Log all authentication attempts |
| Device Fingerprinting | Preventive | Detect logins from unusual devices |

#### Risk Rating

| Factor | Rating |
|--------|--------|
| Likelihood | Medium |
| Impact | High (access to private memories) |
| Overall Risk | High |

---

### Tampering (Data Integrity)

**Threat**: Attacker modifies memory content, metadata, or trust scores.

#### Threat Scenarios

1. **Direct Database Tampering**: Attacker gains database access and modifies records
2. **API Injection**: Attacker submits malicious updates via API
3. **Cache Poisoning**: Attacker modifies cached results
4. **In-Transit Tampering**: Man-in-the-middle modifies requests/responses
5. **Memory History Tampering**: Attacker modifies version history

#### Controls

| Control | Type | Implementation |
|---------|------|-----------------|
| TLS 1.3 | Preventive | All network communication encrypted |
| Database Encryption | Preventive | At-rest encryption for sensitive columns |
| Input Validation | Preventive | Schema validation, type checking, size limits |
| Cryptographic Hashing | Detective | Content hash compared on retrieval |
| Immutable Audit Trail | Detective | Cannot modify audit logs post-creation |
| Digital Signatures | Detective | Critical records signed with keys |
| Optimistic Locking | Preventive | Version column prevents lost updates |
| Transactional Consistency | Preventive | ACID guarantees all-or-nothing updates |
| Cache Invalidation | Preventive | Cache cleared on memory modification |
| Referential Integrity | Preventive | Foreign key constraints |

#### Risk Rating

| Factor | Rating |
|--------|--------|
| Likelihood | Low (encryption + authentication) |
| Impact | Critical (memory data integrity) |
| Overall Risk | High |

---

### Repudiation (Non-Repudiation)

**Threat**: User denies performing an action (e.g., "I didn't delete that memory").

#### Threat Scenarios

1. **User Denial**: User deletes memory, then denies deletion
2. **Agent Denial**: Agent modifies memory, claims it wasn't intentional
3. **Accidental Actions**: User accidentally modifies data, blames system
4. **Log Tampering**: User deletes audit entries

#### Controls

| Control | Type | Implementation |
|---------|------|-----------------|
| Immutable Audit Trail | Preventive | Append-only event log, signed entries |
| User Identification | Preventive | User ID logged with every action |
| Timestamps | Detective | Accurate time recorded for all events |
| Correlation IDs | Detective | Trace related actions across services |
| Approval Workflows | Preventive | Sensitive actions require confirmation |
| Multi-Step Deletion | Preventive | Deletion requires separate confirmation |
| Tamper-Evident Logging | Detective | Detect log modifications via hashing |
| Event Signing | Detective | Cryptographic proof of action |

#### Risk Rating

| Factor | Rating |
|--------|--------|
| Likelihood | Low (audit trail enforcement) |
| Impact | Medium (legal/compliance) |
| Overall Risk | Medium |

---

### Information Disclosure (Privacy)

**Threat**: Unauthorized access to sensitive memory data.

#### Threat Scenarios

1. **Cross-Tenant Leakage**: Attacker accesses other organization's memories
2. **Unauthorized Retrieval**: Attacker queries APIs to dump all memories
3. **Cache Exposure**: Sensitive data left in cache or logs
4. **Backup Leakage**: Attacker accesses unencrypted backups
5. **Search Index Leakage**: Search index contains sensitive phrases
6. **Error Message Leakage**: Error messages expose memory content
7. **Timing Attacks**: Attacker infers memory existence from response times

#### Controls

| Control | Type | Implementation |
|---------|------|-----------------|
| Row-Level Security | Preventive | PostgreSQL RLS enforces tenant isolation |
| Authentication | Preventive | All endpoints require authentication |
| Authorization Checks | Preventive | Verify permissions before data access |
| Encryption at Rest | Preventive | Sensitive columns encrypted |
| Encryption in Transit | Preventive | TLS 1.3 for all network communication |
| Sensitive Data Redaction | Preventive | Redact memory content in logs/errors |
| Cache Filtering | Preventive | Don't cache sensitive memories |
| Response Filtering | Preventive | Filter results per user permissions |
| Backup Encryption | Preventive | Backups encrypted with separate keys |
| Rate Limiting | Preventive | Limit dump attempts |
| Query Complexity Analysis | Preventive | Reject complex queries that expose patterns |
| Constant-Time Comparisons | Preventive | Prevent timing attacks |

#### Risk Rating

| Factor | Rating |
|--------|--------|
| Likelihood | Medium (multi-layered protection) |
| Impact | Critical (memory is sensitive) |
| Overall Risk | High |

---

### Denial of Service

**Threat**: Attacker makes system unavailable or degrades performance.

#### Threat Scenarios

1. **API Flooding**: Attacker sends millions of requests
2. **Large Payload**: Attacker submits massive memory (memory exhaustion)
3. **Complex Query**: Attacker submits query that scans entire database
4. **Embedding Generation Spam**: Attacker triggers expensive embedding operations
5. **Search Index DoS**: Attacker crafts queries to exhaust search capacity
6. **Repair Workflow Overload**: Trigger repair for all memories simultaneously
7. **Kafka Flooding**: Publish massive number of events
8. **Connection Exhaustion**: Attacker opens thousands of connections

#### Controls

| Control | Type | Implementation |
|---------|------|-----------------|
| Rate Limiting | Preventive | Limit requests per user/IP/key |
| Request Timeout | Preventive | Cancel queries exceeding time limit |
| Payload Size Limits | Preventive | Reject requests >50KB |
| Query Complexity Analysis | Preventive | Analyze predicted query cost before execution |
| Connection Pooling | Preventive | Limit total connections |
| Concurrency Limits | Preventive | Limit parallel operations per tenant |
| Memory Limits | Preventive | Restrict memory usage per query |
| Batch Size Limits | Preventive | Limit events processed per batch |
| Load Shedding | Preventive | Reject requests when overloaded |
| Circuit Breaker | Preventive | Fail fast if service degraded |
| DDoS Mitigation | Preventive | Infrastructure-level protection |
| Alerting | Detective | Trigger alerts on anomalous traffic |

#### Risk Rating

| Factor | Rating |
|--------|--------|
| Likelihood | High (easy to execute) |
| Impact | High (service unavailability) |
| Overall Risk | Critical |

---

### Elevation of Privilege

**Threat**: Attacker gains higher permissions than authorized.

#### Threat Scenarios

1. **Role Escalation**: User modifies role in JWT to admin
2. **API Key Privilege Escalation**: API key scope includes unintended actions
3. **SQL Injection**: Attacker injects SQL to bypass authorization
4. **Parameter Tampering**: Attacker modifies workspace_id to access other tenant
5. **Admin Account Compromise**: Attacker obtains admin credentials
6. **Service Account Abuse**: Background service uses overly permissive role
7. **Race Condition**: Attacker exploits timing issue to perform unauthorized action

#### Controls

| Control | Type | Implementation |
|---------|------|-----------------|
| Principle of Least Privilege | Preventive | Each role/key has minimal permissions |
| JWT Signature Verification | Preventive | Verify token signature; cannot forge |
| Parametrized Queries | Preventive | Prevent SQL injection |
| Input Validation | Preventive | Validate all user inputs |
| Authorization Checks | Preventive | Verify permissions before action |
| Tenant Context Validation | Preventive | Double-check workspace_id match |
| Role-Based Access Control | Preventive | Defined roles with specific permissions |
| Attribute-Based Access | Preventive | Fine-grained permissions per resource |
| Admin MFA | Preventive | Admin operations require second factor |
| Audit Logging | Detective | Log all privilege escalation attempts |
| Regular Access Reviews | Detective | Periodic review of active permissions |

#### Risk Rating

| Factor | Rating |
|--------|--------|
| Likelihood | Low (strong validation) |
| Impact | Critical (full system compromise) |
| Overall Risk | High |

---

## Threat-Control Mapping

| Threat | Control | Effectiveness |
|--------|---------|----------------|
| Spoofing | OIDC + MFA | 95% |
| Tampering | TLS + encryption | 98% |
| Repudiation | Audit trail + signatures | 99% |
| Information Disclosure | RLS + encryption | 97% |
| Denial of Service | Rate limiting + timeouts | 85% |
| Elevation of Privilege | JWT verification + RBAC | 99% |

## Attack Scenarios & Responses

### Scenario 1: Cross-Tenant Data Leakage

**Attacker Goal**: Read memories from Organization B using Organization A credentials

**Attack Path**:
```
1. Obtain JWT for Organization A user
2. Modify JWT workspace_id claim to Organization B's ID
3. Submit modified JWT to API
4. API returns Organization B memories
```

**Detection & Response**:
```
1. Application layer validates workspace_id matches user's actual workspace
2. Database RLS policy denies query at SQL layer
3. Audit log records failed access attempt
4. Alert triggers on RLS policy violation
5. Incident response team investigates
```

**Risk Reduction**: 99.9% (two independent controls)

---

### Scenario 2: Memory Poisoning Attack

**Attacker Goal**: Inject false memories to corrupt user's knowledge base

**Attack Path**:
```
1. Craft memory with prompt injection payload
2. Submit via API with high confidence values
3. Memory appears in search results for related queries
4. User acts on false information
```

**Detection & Response**:
```
1. Input validation detects injection patterns
2. Memory marked CONTESTED if contradicts existing
3. Trust score reduced due to suspicious patterns
4. Repair engine analyzes for anomalies
5. Admin notified of security incident
6. Memory can be quarantined
```

**Risk Reduction**: 90% (detection → manual review required)

---

### Scenario 3: API Key Compromise

**Attacker Goal**: Use leaked API key to dump all organization's memories

**Attack Path**:
```
1. Find exposed API key in public repository
2. Use key to authenticate to API
3. Query all memories with high limits
4. Exfiltrate data
```

**Detection & Response**:
```
1. Rate limiter detects unusual query patterns
2. Automated alert on bulk data retrieval
3. API key access logged with timestamp
4. Key automatically rate-limited
5. Organization notified
6. Key revoked after confirmation
```

**Risk Reduction**: 85% (detection → containment required)

---

### Scenario 4: Database Direct Access

**Attacker Goal**: Connect directly to PostgreSQL database

**Attack Path**:
```
1. Network reconnaissance finds database IP
2. Brute force database user password
3. Connect to PostgreSQL as privileged user
4. Query all data directly
```

**Detection & Response**:
```
1. Database in private network (no direct access)
2. Failed login attempts logged and alerted
3. Network policies restrict access
4. Connection attempts trigger incident response
5. VPN/bastion host required for DBA access
6. All DBA queries logged and audited
```

**Risk Reduction**: 99% (network isolation + access controls)

---

### Scenario 5: Backup Data Theft

**Attacker Goal**: Access unencrypted backups to steal memories

**Attack Path**:
```
1. Gain access to backup storage (S3, GCS, etc.)
2. Download unencrypted backup file
3. Parse SQL dump to extract data
```

**Detection & Response**:
```
1. Backups encrypted with encryption key
2. Encryption key stored in separate key management system
3. Access to backups requires separate authentication
4. Backup access attempts logged
5. Alert on unusual backup access
6. Automated validation that backups are encrypted
```

**Risk Reduction**: 98% (encryption + separate key management)

---

## Residual Risks

### Accepted Risks

1. **Shared Infrastructure Risk**: Multiple tenants in same database → noisy neighbor possible
   - Mitigation: Resource limits, separate high-tier database available
   - Tolerance: Acceptable for free/pro tier

2. **Backup Latency**: Deleted data persists briefly in backups
   - Mitigation: Rotation policy (keep only 7 days), encryption
   - Tolerance: Acceptable under backup retention policy

3. **External API Dependency**: Embedding service failure impacts search
   - Mitigation: Fallback to keyword search
   - Tolerance: Degraded mode acceptable

4. **Network Latency Attacks**: Timing analysis of responses
   - Mitigation: Constant-time comparisons for critical operations
   - Tolerance: Theoretical attack, low practical likelihood

### Monitored Risks

1. **Zero-Day Vulnerabilities**: Unpatched security flaws
   - Mitigation: Rapid patching process, security monitoring
   - Review: Quarterly security audit

2. **Insider Threats**: Rogue employee with database access
   - Mitigation: Principle of least privilege, audit logging, access reviews
   - Review: Continuous monitoring

3. **Supply Chain Attacks**: Compromised dependencies
   - Mitigation: Dependency scanning, version pinning
   - Review: Security advisories subscribed

## Security Controls Checklist

### Authentication & Authorization
- [ ] OIDC configured and tested
- [ ] MFA enforced for privileged users
- [ ] API keys have scoped permissions
- [ ] JWT tokens properly signed and validated
- [ ] Tokens expire after reasonable time
- [ ] Refresh tokens stored securely

### Data Protection
- [ ] TLS 1.3 for all external traffic
- [ ] Encryption at rest for sensitive columns
- [ ] Database backups encrypted
- [ ] Encryption keys managed separately
- [ ] Row-level security enabled in PostgreSQL
- [ ] Sensitive data not logged

### Audit & Logging
- [ ] All API calls logged with user context
- [ ] Failed authentication logged
- [ ] Authorization failures logged
- [ ] Data modifications logged
- [ ] Deletion requests logged
- [ ] Logs immutable and tamper-evident

### Network Security
- [ ] Database on private network
- [ ] No direct internet access to databases
- [ ] VPN/bastion required for DBA access
- [ ] Network policies restrict traffic
- [ ] DDoS mitigation active

### Incident Response
- [ ] Incident response plan documented
- [ ] Alert thresholds configured
- [ ] On-call team assigned
- [ ] Runbooks for common incidents
- [ ] Recovery procedures tested

## References

- STRIDE Threat Modeling: https://en.wikipedia.org/wiki/STRIDE_(security)
- OWASP Top 10: https://owasp.org/Top10/
- CWE Top 25: https://cwe.mitre.org/top25/
- NIST Cybersecurity Framework: https://www.nist.gov/cyberframework/

## Related Documentation

- [Security Architecture (SECURITY.md)](../security/compliance.md)
- [Authorization Model (ADR-005)](../architecture/adr/ADR-005-multi-tenancy-approach.md)
- [Data Models](../api/data-models.md)
