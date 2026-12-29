# MemoryTrust Compliance & Privacy

## GDPR Compliance

### Legal Basis

MemoryTrust operates on these legal bases:

| Use Case | Legal Basis |
|----------|------------|
| User account management | Contract |
| Memory storage | Legitimate interest (user request) |
| System improvements | Legitimate interest |
| Security & fraud prevention | Legitimate interest |
| Compliance with law | Legal obligation |

### User Rights Implementation

#### 1. Right to Access

Users can export their data in machine-readable format:

```bash
curl -X POST https://api.memorytrust.dev/api/v1/users/me/export \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "format": "json",
    "include": ["memories", "audit_log", "profile"]
  }'
```

**Response**: Downloadable JSON file with:
- All memories and versions
- Audit log entries related to user
- Account information
- API keys (without secrets)

**SLA**: Available within 30 days

---

#### 2. Right to Rectification

Users can update incorrect information:

```bash
curl -X PUT https://api.memorytrust.dev/api/v1/memories/mem_123 \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "content": "Corrected information",
    "reason": "GDPR_RECTIFICATION"
  }'
```

---

#### 3. Right to Erasure ("Right to Be Forgotten")

Users can request complete deletion:

```bash
curl -X DELETE https://api.memorytrust.dev/api/v1/users/me \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "reason": "GDPR_ERASURE_REQUEST",
    "password_confirmation": "..."
  }'
```

**Deletion Process**:
```
1. User submits deletion request
2. Send confirmation email to user
3. User confirms via email link (7-day window)
4. After confirmation:
   - All memories deleted (hard delete)
   - All versions deleted
   - All audit logs deleted
   - Profile deleted
   - Backups excluded from retention
5. Confirmation email sent
6. Data retained only as legally required
```

**Data Retained After Deletion**:
- Anonymized transaction records (payment audit trail)
- Anonymized usage statistics (service improvements)
- Investigation records (if incident occurred)

---

#### 4. Right to Data Portability

Users can export data in portable format:

```bash
curl -X POST https://api.memorytrust.dev/api/v1/users/me/data-portability \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "format": "json"
  }'
```

**Supported Formats**:
- JSON (default)
- CSV
- XML

---

#### 5. Right to Restrict Processing

Users can restrict how data is processed:

```bash
curl -X POST https://api.memorytrust.dev/api/v1/users/me/restrict-processing \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "restrictions": ["analytics", "ml_training"]
  }'
```

**After Restriction**:
- Memories stored but not searchable
- Not used for training/analytics
- Not available for repair workflows
- Can still access owned memories

---

#### 6. Right to Object

Users can object to processing:

```bash
curl -X POST https://api.memorytrust.dev/api/v1/users/me/object \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "purpose": "MARKETING",
    "object_type": "EMAIL"
  }'
```

**After Objection**:
- Added to do-not-contact list
- Communications stop
- Object status logged

---

### Data Retention Policies

```yaml
default_retention:
  active_memories: unlimited           # Until user deletes
  deleted_memories: 7 days             # For recovery
  audit_logs: 7 years                  # For compliance
  backups: 30 days                     # For recovery
  
user_deletion:
  memories: immediately (hard delete)
  versions: immediately (hard delete)
  audit_logs: immediately (hard delete)
  encrypted_backups: retain per policy
  
backup_retention:
  production: 7 days daily + 4 weeks
  enterprise: customizable per contract
```

### Data Processing Agreement (DPA)

MemoryTrust provides Standard Contractual Clauses (SCCs) for international data transfers.

**Processor Commitments**:
- Process data only as instructed
- Implement technical and organizational measures
- Ensure subprocessors meet same obligations
- Notify of data breaches within 72 hours
- Provide audit reports annually

### Privacy Controls

#### Consent Management

```bash
# Get user consent preferences
curl -X GET https://api.memorytrust.dev/api/v1/users/me/consent \
  -H "Authorization: Bearer $TOKEN"

# Update consent
curl -X PUT https://api.memorytrust.dev/api/v1/users/me/consent \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "marketing_emails": false,
    "analytics": true,
    "ml_training": false
  }'
```

#### Privacy Settings

```json
{
  "privacy_level": "MAXIMUM",
  "allow_analytics": false,
  "allow_ml_training": false,
  "allow_profiling": false,
  "data_retention_days": 90,
  "auto_delete_enabled": true,
  "public_profile": false,
  "api_access_audit": true
}
```

---

## CCPA Compliance

### Consumer Rights

#### 1. Right to Know

Same as GDPR right to access.

#### 2. Right to Delete

Same process as GDPR right to erasure.

#### 3. Right to Opt-Out of Sale

MemoryTrust does NOT sell personal information. This right is inapplicable but documented.

```bash
curl -X POST https://api.memorytrust.dev/api/v1/users/me/ccpa/opt-out \
  -H "Authorization: Bearer $TOKEN"
```

#### 4. Right to Limit Use

Users can restrict data use:

```bash
curl -X POST https://api.memorytrust.dev/api/v1/users/me/ccpa/limit-use \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "purpose": "MARKETING"
  }'
```

### CCPA Privacy Notice

Required disclosures:

```markdown
# MemoryTrust California Privacy Notice

## Categories Collected
- Identifiers (email, IP address)
- Commercial information (payment history)
- Usage data (search queries)
- Device information (browser, OS)

## Purposes
- Provide service
- Personalization
- Security and fraud prevention
- Compliance with law

## Sharing
- Shared with subprocessors only
- Never sold to third parties
- Shared if legally required

## Retention
- Until account deletion
- 7 days after deletion (recovery window)
```

---

## HIPAA Compliance

### Business Associate Agreement (BAA)

For healthcare customers, MemoryTrust can execute BAAs with:

#### Technical Safeguards

```yaml
access_controls:
  unique_user_identification: required
  emergency_access_procedures: documented
  encryption_decryption: AES-256-GCM
  audit_controls: all_access_logged

transmission_security:
  encryption_in_transit: TLS_1_3
  integrity_check: HMAC_SHA_256
  
physical_safeguards:
  facility_access_controls: restricted
  workstation_security: encrypted_drives
  device_control: inventory_tracking

audit_controls:
  logging: all_operations
  retention: 6_years
  review: quarterly
```

#### Administrative Safeguards

```yaml
security_management_process:
  risk_analysis: annual
  security_standards: documented
  sanction_policy: defined
  security_awareness: trained_staff

assigned_security_responsibility:
  officer: designated
  authority: documented
  reporting: board_level

workforce_security:
  access_management: role_based
  supervision: monitored
  termination_procedures: defined

information_access_management:
  authorization_verification: pre_access
  access_control: role_specific
```

#### Organizational Policies

```yaml
workforce_security:
  nondisclosure_agreements: all_staff
  authorization_verification: documented
  
information_access_management:
  minimum_necessary: enforced
  
security_awareness_training:
  frequency: annual
  topics:
    - access_controls
    - password_management
    - incident_response
  documentation: certificates_kept
  
security_incident_procedures:
  documentation: immediate
  notification: 60_days
  forensics: evidence_preserved
```

### HIPAA Incident Response

```
1. Discover breach
2. Log discovery date/time
3. Assess impact (unauthorized access/acquisition)
4. If BREACH:
   a. Document affected individuals
   b. Notify individuals within 60 days
   c. Notify media (if >500 residents of state)
   d. Notify HHS
   e. Full documentation to BAA customer
5. Forensic investigation
6. Policy updates
7. Lessons learned documentation
```

### HIPAA-Ready Configuration

```bash
# Enable HIPAA compliance mode
curl -X PUT https://api.memorytrust.dev/api/v1/workspace/settings \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "compliance_mode": "HIPAA",
    "encryption_at_rest": true,
    "audit_logging": true,
    "mfa_required": true,
    "session_timeout_minutes": 15,
    "require_baa": true
  }'
```

---

## SOC 2 Type II Compliance

### Trust Service Principles

#### 1. Security

```yaml
access_controls:
  - User authentication via OIDC
  - Role-based access control
  - API key scoping
  - Admin MFA required
  
monitoring:
  - Continuous audit logging
  - Real-time alerting
  - Anomaly detection
  
incident_response:
  - Defined procedures
  - 24/7 on-call team
  - Recovery procedures tested
  
monitoring_and_logging:
  - All operations logged
  - Secure log storage
  - Log retention: 7 years
```

#### 2. Availability

```yaml
monitoring:
  - Uptime target: 99.9%
  - Health checks: every 60 seconds
  - Alert threshold: immediately
  
incident_response:
  - P1 response: 15 minutes
  - P2 response: 1 hour
  - P3 response: 4 hours
  
backup_recovery:
  - Daily automated backups
  - Recovery tested: monthly
  - RTO: 1 hour
  - RPO: 1 hour
```

#### 3. Processing Integrity

```yaml
system_monitoring:
  - Input validation: all data
  - Error handling: documented
  - Processing verification: checksums
  
change_management:
  - Change requests: documented
  - Testing: pre-production
  - Rollback: planned
```

#### 4. Confidentiality

```yaml
encryption:
  in_transit: TLS_1_3
  at_rest: AES_256_GCM
  key_management: AWS_KMS
  
access_control:
  user_authentication: OIDC_MFA
  data_classification: implemented
  
data_retention:
  policy: documented
  enforcement: automated
  deletion: verified
```

#### 5. Privacy

```yaml
collection:
  - Purpose: clearly stated
  - Consent: verified
  - Minimization: only necessary data
  
access:
  - User: can export data
  - Transparency: privacy notice
  
deletion:
  - User: can request deletion
  - Verification: deletion logged
  - Retention: policy followed
```

### SOC 2 Audit Schedule

- **Type I**: Annual (point-in-time assessment)
- **Type II**: Semi-annual (operational assessment over 6 months)

---

## PCI DSS Compliance

### Applicability

MemoryTrust processes payment data for subscription billing.

**Compliance Level**: Level 2 (100K-6M transactions/year)

### Key Controls

```yaml
network_security:
  firewall_configuration: required
  no_direct_internet: databases
  network_segmentation: implemented
  
access_control:
  authentication: strong
  mfa: admin_access
  default_deny: policy
  role_based_access: enforced
  
cryptography:
  encryption_in_transit: TLS
  encryption_at_rest: AES_256
  key_management: HSM_stored
  
testing_monitoring:
  vulnerability_scans: quarterly
  penetration_testing: annual
  security_assessment: annual
  
incident_management:
  procedures: documented
  response_team: assigned
  forensic_investigation: capability
  
vendor_management:
  assessment: required
  contracts: in_place
```

### Cardholder Data Security

```yaml
storage:
  full_pan: not_stored
  min_last_4_digits: only_stored
  cvv: never_stored
  expiration: encrypted_if_stored

transmission:
  protocol: TLS_1_2_minimum
  encryption: mandatory
  no_clear_text: policy

deletion:
  secure_wipe: on_retention_expiry
  verification: audit_trail
```

---

## Data Classification & Handling

### Classification Levels

```
PUBLIC
├─ General product information
├─ Public API documentation
└─ Anonymized research data

INTERNAL
├─ System logs
├─ Configuration
└─ Performance metrics

CONFIDENTIAL
├─ User account information
├─ API keys
├─ Authentication tokens
├─ Personal memories
└─ Payment information

RESTRICTED
├─ Deleted memories (recovery window)
├─ Private deletion evidence
├─ Security incident details
└─ Cryptographic keys
```

### Handling Rules

```yaml
PUBLIC:
  storage: any_system
  transmission: http_ok
  backup: standard
  retention: indefinite

INTERNAL:
  storage: internal_only
  transmission: https_required
  backup: encrypted
  retention: 1_year

CONFIDENTIAL:
  storage: encryption_required
  transmission: tls_1_3
  backup: encrypted_isolated
  retention: until_deletion
  access: authenticated_users_only
  logging: sensitive_data_redacted

RESTRICTED:
  storage: encrypted_air_gapped
  transmission: manual_key_exchange
  backup: separately_encrypted
  retention: legal_hold
  access: legal_team_only
  destruction: multi_party_verification
```

---

## Audit & Monitoring

### Audit Log Contents

Every audit event includes:

```json
{
  "timestamp": "2026-12-29T14:30:00Z",
  "user_id": "user_123",
  "user_email": "user@example.com",
  "action": "MEMORY_CREATED",
  "resource_type": "MEMORY",
  "resource_id": "mem_456",
  "result": "SUCCESS",
  "details": {
    "memory_category": "PREFERENCE",
    "data_classification": "CONFIDENTIAL"
  },
  "ip_address": "192.168.1.100",
  "user_agent": "Mozilla/5.0...",
  "correlation_id": "corr_789",
  "api_key_id": "key_123"
}
```

### Audit Log Access

```bash
# Admin queries audit logs (limited to own organization)
curl -X GET "https://api.memorytrust.dev/api/v1/audit?start_date=2026-01-01" \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# Logs cannot be modified or deleted
# Deletion blocker enforces immutability
```

### Compliance Reports

```bash
# Generate compliance report
curl -X POST https://api.memorytrust.dev/api/v1/reports/compliance \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "framework": "SOC2",
    "period": "2026-01-01_2026-12-31",
    "include": ["audit_summary", "incidents", "policy_changes"]
  }'
```

---

## Attestations

MemoryTrust maintains the following certifications:

- [ ] ISO 27001 (Information Security Management)
- [ ] SOC 2 Type II (annual)
- [ ] GDPR Compliant (self-attestation)
- [ ] CCPA Compliant (self-attestation)
- [ ] HIPAA Ready (optional BAA available)
- [ ] PCI DSS Level 2 (payment processing)

---

## References

- [GDPR Official Text](https://gdpr-info.eu/)
- [CCPA Regulations](https://oag.ca.gov/privacy/ccpa)
- [HIPAA Security Rule](https://www.hhs.gov/hipaa/for-professionals/security/index.html)
- [SOC 2 Trust Principles](https://us.aicpa.org/interestareas/informationtechnology/assuranceadvisoryservices/aicpasoc2report)
- [PCI DSS Standard](https://www.pcisecuritystandards.org/)
- [Privacy Impact Assessment Template](https://www.dpia-template.org/)

## Related Documentation

- [Threat Model & Risk Analysis](./threat-model.md)
- [Security Architecture (main SECURITY.md)](../../SECURITY.md)
- [ADR-005: Multi-Tenancy](../architecture/adr/ADR-005-multi-tenancy-approach.md)
