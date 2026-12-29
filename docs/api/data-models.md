# MemoryTrust Data Models

## Memory Entity

### Core Fields

```json
{
  "id": "mem_123abc",
  "external_id": "uuid_v4_string",
  "workspace_id": 100,
  "agent_id": "agent_xyz_001",
  "content": "User prefers async/await patterns in Python",
  "content_hash": "sha256_hash_of_content",
  "summary": "Preference for async/await concurrency pattern",
  "status": "ACTIVE",
  "category": "PREFERENCE",
  "trust_level": "HIGH",
  "trust_score": 0.75,
  "embedding": [0.123, -0.456, 0.789, ...],
  "source_context": "Extracted from conversation about Python patterns",
  "source_agent": "user_agent_identifier",
  "source_timestamp": "2026-12-29T14:30:00Z",
  "tags": ["programming", "python", "concurrency", "async"],
  "metadata": {
    "conversation_id": "conv_123",
    "confidence": "0.95",
    "model_version": "v1.2",
    "user_feedback": "correct"
  },
  "created_at": "2026-12-29T14:30:00Z",
  "updated_at": "2026-12-29T14:35:00Z",
  "expires_at": "2027-12-29T14:30:00Z",
  "deleted_at": null,
  "version": 2
}
```

### Status Values

| Status | Description |
|--------|-------------|
| CANDIDATE | New memory awaiting validation |
| VALIDATING | Currently being verified by repair engine |
| REJECTED | Failed validation checks |
| ACTIVE | Approved and searchable |
| CONTESTED | Has contradicting memories; still searchable |
| SUPERSEDED | Replaced by newer version; kept for history |
| EXPIRED | Exceeded retention period; not searchable |
| REPAIR_PENDING | Scheduled for self-repair |
| DELETION_PENDING | Marked for deletion; not searchable |
| DELETED | Hard deleted |
| QUARANTINED | Under security review; not searchable |

### Category Values

| Category | Purpose |
|----------|---------|
| GENERAL | Uncategorized information |
| CONVERSATION | From conversational context |
| CONTEXT | Background/situational information |
| INSTRUCTION | Procedural or how-to information |
| CONSTRAINT | Rules or limitations to follow |
| PREFERENCE | User or agent preferences |
| FACT | Factual assertions |
| OPERATION | Operational/technical information |
| TEMPORARY | Short-lived information |
| CRITICAL | High-importance information |

### Trust Level Values

| Level | Score Range | Meaning |
|-------|-------------|---------|
| UNVERIFIED | 0.0 - 0.2 | No verification attempted |
| LOW | 0.2 - 0.4 | Some concerns but stored |
| MEDIUM | 0.4 - 0.6 | Partial verification |
| HIGH | 0.6 - 0.8 | Well-verified |
| CRITICAL | 0.8 - 1.0 | Highly critical and verified |

## Memory Version Entity

```json
{
  "id": "memv_456def",
  "memory_id": "mem_123abc",
  "version_number": 2,
  "content": "User prefers async/await patterns in Python",
  "changed_by": "user_789",
  "change_reason": "Updated based on user confirmation",
  "change_type": "UPDATE",
  "metadata": {
    "batch_id": "batch_123"
  },
  "created_at": "2026-12-29T14:35:00Z"
}
```

### Change Types

- `CREATE`: Initial creation
- `UPDATE`: Content modified
- `RESTORE`: Restored from deletion
- `AUTO_REPAIR`: Automatically repaired
- `MANUAL_REVIEW`: Updated after manual review
- `SUPERSEDE`: Marked as superseded

## Trust Assessment Entity

```json
{
  "id": "ta_789ghi",
  "memory_id": "mem_123abc",
  "assessor": "automated_validation_v1",
  "type": "AUTOMATED_VALIDATION",
  "trust_score": 0.75,
  "trust_level": "HIGH",
  "status": "COMPLETED",
  "factors": {
    "source_credibility": 0.80,
    "content_consistency": 0.72,
    "temporal_validity": 0.75,
    "similarity_to_existing": 0.70,
    "linguistic_markers": 0.76
  },
  "reasoning": "Memory shows high consistency with user profile and similar statements",
  "evidence": [
    {
      "type": "consistency_check",
      "result": "PASS",
      "details": "Matches 5 similar existing memories"
    },
    {
      "type": "linguistic_analysis",
      "result": "PASS",
      "details": "Natural language, no injection patterns detected"
    }
  ],
  "is_rejected": false,
  "rejection_reason": null,
  "is_final": false,
  "created_at": "2026-12-29T14:30:30Z",
  "resolved_at": "2026-12-29T14:30:45Z"
}
```

### Assessment Type Values

- `AUTOMATED_VALIDATION`: Automated checks (injection, PII, consistency)
- `AUTOMATED_DEDUPLICATION`: Duplicate detection
- `MANUAL_REVIEW`: Human review
- `CONFLICT_DETECTION`: Contradiction analysis
- `CONSISTENCY_CHECK`: Cross-memory validation
- `SECURITY_SCAN`: Security threat assessment

### Assessment Status Values

- `PENDING`: Awaiting processing
- `IN_PROGRESS`: Currently being processed
- `COMPLETED`: Assessment finished
- `FAILED`: Assessment encountered error
- `SKIPPED`: Skipped by configuration
- `INCONCLUSIVE`: Cannot determine (requires manual review)

## Provenance Event Entity

```json
{
  "id": "prov_111jkl",
  "memory_id": "mem_123abc",
  "event_type": "CREATED",
  "actor_id": "agent_xyz",
  "actor_type": "AGENT",
  "actor_name": "agent_xyz_001",
  "source_type": "DIRECT_USER_STATEMENT",
  "details": {
    "conversation_id": "conv_123",
    "user_statement": "I prefer async/await",
    "extraction_confidence": 0.95
  },
  "signature": "cryptographic_signature_if_required",
  "timestamp": "2026-12-29T14:30:00Z",
  "correlation_id": "corr_abc123"
}
```

### Event Types

- `CREATED`: Memory initially created
- `UPDATED`: Memory content modified
- `VERIFIED`: Manual verification occurred
- `CONFLICT_DETECTED`: Conflicting memory found
- `REPAIR_SUGGESTED`: Repair engine suggested fix
- `REPAIR_APPLIED`: Repair executed
- `EXPIRED`: Reached expiration time
- `SUPERSEDED`: Replaced by newer memory
- `DELETION_REQUESTED`: Deletion initiated
- `DELETED`: Hard deleted

### Source Types

- `CONVERSATION`: From chat/conversation
- `USER_INPUT`: Direct user statement
- `DOCUMENT_ANALYSIS`: From document
- `KNOWLEDGE_BASE`: From knowledge base
- `INFERENCE`: System inferred
- `EXTERNAL_API`: From external service
- `AGENT_DISCOVERY`: Agent discovered
- `USER_FEEDBACK`: User corrected/confirmed
- `SYSTEM_LOG`: From system logs

## Conflict Record Entity

```json
{
  "id": "conf_222mno",
  "workspace_id": 100,
  "memory_a_id": "mem_111",
  "memory_b_id": "mem_222",
  "memory_a_content": "User prefers async/await",
  "memory_b_content": "User prefers callbacks",
  "memory_a_trust_score": 0.80,
  "memory_b_trust_score": 0.70,
  "conflict_type": "DIRECT_CONTRADICTION",
  "conflict_severity": "HIGH",
  "semantic_similarity": 0.92,
  "temporal_overlap": true,
  "confidence_score": 0.92,
  "analysis": {
    "contradicts_on_dimension": "concurrency_preference",
    "likely_root_cause": "changed_preference",
    "suggested_resolution": "DELETE_OLDER"
  },
  "repair_suggestions": [
    {
      "action": "DELETE",
      "target_memory_id": "mem_222",
      "reasoning": "Older memory, lower trust score, contradicted by recent statement",
      "confidence": 0.85
    },
    {
      "action": "MERGE",
      "new_content": "User prefers async/await over callbacks",
      "reasoning": "Synthesize both memories into clearer statement",
      "confidence": 0.70
    }
  ],
  "status": "PENDING",
  "detected_at": "2026-12-29T14:30:00Z",
  "resolved_at": null,
  "resolution": null,
  "resolution_notes": null
}
```

### Conflict Types

- `DIRECT_CONTRADICTION`: Memories directly contradict each other
- `SOFT_CONFLICT`: Memories somewhat conflict but could coexist
- `LOGICAL_INCONSISTENCY`: Memories logically inconsistent
- `TEMPORAL_CONFLICT`: Same fact but different timing
- `CONTEXT_DEPENDENT`: Valid in different contexts

## Security Incident Entity

```json
{
  "id": "sec_333pqr",
  "workspace_id": 100,
  "memory_id": "mem_123abc",
  "incident_type": "PROMPT_INJECTION_DETECTED",
  "severity": "HIGH",
  "status": "QUARANTINED",
  "details": {
    "injection_patterns": [
      "ignore_previous_instructions",
      "xml_tags_detected"
    ],
    "confidence": 0.88,
    "analysis": "Memory contains suspicious instruction patterns"
  },
  "action_taken": "QUARANTINE",
  "action_details": {
    "quarantine_reason": "Suspected prompt injection",
    "original_status": "CANDIDATE"
  },
  "created_at": "2026-12-29T14:30:00Z",
  "resolved_at": null,
  "resolution": null
}
```

### Incident Types

- `PROMPT_INJECTION_DETECTED`
- `MALICIOUS_INSTRUCTION`
- `PII_DETECTED`
- `CREDENTIAL_DETECTED`
- `SUSPICIOUS_PATTERN`
- `UNAUTHORIZED_ACCESS_ATTEMPT`
- `DATA_INTEGRITY_VIOLATION`
- `QUOTA_EXCEEDED`

## User & Authentication

### User Entity

```json
{
  "id": "usr_444stu",
  "workspace_id": 100,
  "email": "user@example.com",
  "name": "John Doe",
  "role": "OWNER",
  "status": "ACTIVE",
  "mfa_enabled": true,
  "last_login_at": "2026-12-29T12:00:00Z",
  "created_at": "2026-12-29T00:00:00Z"
}
```

### Access Token Entity

```json
{
  "id": "tok_555vwx",
  "user_id": "usr_444stu",
  "token_type": "BEARER",
  "scope": ["memory.read", "memory.write", "conflict.read"],
  "expires_at": "2026-12-29T15:30:00Z",
  "created_at": "2026-12-29T14:30:00Z",
  "last_used_at": "2026-12-29T14:30:30Z"
}
```

## Organization & Workspace

### Organization Entity

```json
{
  "id": "org_666yza",
  "name": "Example Corp",
  "slug": "example-corp",
  "plan": "PRO",
  "status": "ACTIVE",
  "features": [
    "advanced_search",
    "api_access",
    "webhooks",
    "advanced_analytics"
  ],
  "created_at": "2026-01-01T00:00:00Z"
}
```

### Workspace Entity

```json
{
  "id": 100,
  "organization_id": "org_666yza",
  "name": "Main Workspace",
  "description": "Default workspace",
  "settings": {
    "retention_days": 365,
    "default_trust_threshold": 0.5,
    "auto_repair_enabled": true,
    "conflict_resolution_mode": "MANUAL"
  },
  "created_at": "2026-01-01T00:00:00Z"
}
```

## Audit Log Entity

```json
{
  "id": "aud_777bcd",
  "workspace_id": 100,
  "user_id": "usr_444stu",
  "resource_type": "MEMORY",
  "resource_id": "mem_123abc",
  "action": "UPDATE",
  "action_details": {
    "field_changed": "content",
    "old_value": "...",
    "new_value": "..."
  },
  "result": "SUCCESS",
  "ip_address": "192.168.1.1",
  "user_agent": "Mozilla/5.0...",
  "timestamp": "2026-12-29T14:35:00Z"
}
```

## JSON Schema Examples

### Memory Creation Request

```json
{
  "type": "object",
  "required": ["content"],
  "properties": {
    "content": {
      "type": "string",
      "minLength": 1,
      "maxLength": 50000,
      "description": "Memory content"
    },
    "category": {
      "type": "string",
      "enum": ["GENERAL", "CONVERSATION", "CONTEXT", "INSTRUCTION", "CONSTRAINT", "PREFERENCE", "FACT", "OPERATION", "TEMPORARY", "CRITICAL"],
      "default": "GENERAL"
    },
    "trust_level": {
      "type": "string",
      "enum": ["UNVERIFIED", "LOW", "MEDIUM", "HIGH", "CRITICAL"],
      "default": "UNVERIFIED"
    },
    "source_type": {
      "type": "string",
      "enum": ["CONVERSATION", "USER_INPUT", "DOCUMENT_ANALYSIS", "KNOWLEDGE_BASE", "INFERENCE", "EXTERNAL_API", "AGENT_DISCOVERY", "USER_FEEDBACK", "SYSTEM_LOG"]
    },
    "agent_id": {
      "type": "string"
    },
    "tags": {
      "type": "array",
      "items": {"type": "string"},
      "maxItems": 20
    },
    "metadata": {
      "type": "object",
      "additionalProperties": {"type": "string"}
    },
    "expires_at": {
      "type": "string",
      "format": "date-time"
    }
  }
}
```

### Memory Search Request

```json
{
  "type": "object",
  "required": ["query"],
  "properties": {
    "query": {
      "type": "string",
      "minLength": 1,
      "maxLength": 10000
    },
    "strategy": {
      "type": "string",
      "enum": ["semantic", "keyword", "hybrid", "graph"],
      "default": "hybrid"
    },
    "limit": {
      "type": "integer",
      "minimum": 1,
      "maximum": 100,
      "default": 10
    },
    "include_contested": {
      "type": "boolean",
      "default": false
    },
    "min_trust_score": {
      "type": "number",
      "minimum": 0,
      "maximum": 1,
      "default": 0
    },
    "filters": {
      "type": "object",
      "properties": {
        "agent_id": {"type": "string"},
        "category": {"type": "string"},
        "status": {"type": "string"}
      }
    }
  }
}
```

## Relationships & Cascades

```
Organization
  ├── Workspace (1:1)
  └── Users (1:*)
      └── Audit Logs (1:*)

Workspace
  ├── Memories (1:*)
  │   ├── Memory Versions (1:*)
  │   ├── Trust Assessments (1:*)
  │   ├── Provenance Events (1:*)
  │   ├── Security Incidents (1:*)
  │   └── Conflicts (*)
  ├── Conflict Records (1:*)
  └── Audit Logs (1:*)

User
  ├── API Keys (1:*)
  ├── Webhooks (1:*)
  └── Audit Logs (1:*)
```

## Field Constraints & Validations

| Field | Type | Constraint | Example |
|-------|------|-----------|---------|
| content | string | 1-50000 chars | "User prefers async/await" |
| content_hash | string | SHA256 hex | "abc123def456..." |
| trust_score | float | 0.0-1.0 | 0.75 |
| expires_at | timestamp | future date | "2027-12-29T14:30:00Z" |
| tags | array | 0-20 items | ["programming", "python"] |
| agent_id | string | 1-255 chars | "agent_xyz_001" |
| email | string | valid email | "user@example.com" |

## References

- [API Endpoints](./endpoints.md)
- [Database Schema](../architecture/)
- [Security Model](../security/)
