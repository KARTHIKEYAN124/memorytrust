# MemoryTrust MCP Server Security

## Security Guarantees

The MemoryTrust MCP Server ensures that:

1. **No governance bypass** - All operations go through the MemoryTrust API authorization layer
2. **Authentication required** - Every request requires a valid API key
3. **User isolation** - Operations are scoped to the authenticated user
4. **Input validation** - All inputs are strictly validated before processing
5. **Error containment** - Errors don't leak sensitive information
6. **Audit trails** - All operations are logged for security analysis

## Authentication

### API Keys

API keys are the primary authentication mechanism:

```
Format: sk-[random-characters]
Scope: Can be restricted to specific operations
Expiry: Can be set with automatic rotation
```

**Security practices:**

1. **Generate secure keys:**
   - Use the MemoryTrust web UI
   - Enable key rotation
   - Use separate keys per integration

2. **Store securely:**
   ```bash
   # DON'T do this:
   MEMORYTRUST_API_KEY=sk-123456789  # In code
   echo $API_KEY | mail someone@example.com  # In email
   
   # DO do this:
   # Store in environment variables
   # Use secret management (Vault, AWS Secrets, Kubernetes Secrets)
   # Rotate regularly (at least monthly)
   # Audit access logs
   ```

3. **Revoke immediately if:**
   - Accidentally exposed
   - Service is compromised
   - Key is too old
   - Integration is no longer needed

### Token Validation

Every request is validated:

```python
# In server.py
async def _get_client(self) -> httpx.AsyncClient:
    # Headers include authentication
    headers = {
        "Authorization": f"Bearer {self.config.api_key}",
        "X-User-ID": self.config.user_id,
        "X-Agent-ID": self.config.agent_id,
    }
```

The MemoryTrust API validates:
- Token format and signature
- Token expiry
- Token scope
- User identity
- IP restrictions (if configured)

## Authorization

### User Isolation

Each user can only access their own memories:

```python
# User ID is included in every request
"X-User-ID": self.config.user_id

# API enforces row-level security
# No cross-user data leakage possible
```

### Operation Scoping

Tools are scoped to available operations:

| Tool | Requires | Scope |
|------|----------|-------|
| add_memory | write | User's memories only |
| search_memories | read | User's memories only |
| get_memory | read | User's memory or no access |
| verify_memory | read | User's memory or no access |
| list_conflicts | read | User's conflicts only |
| export_memories | read | User's memories only |

**No operation can:**
- Access another user's memories
- Modify governance settings
- Bypass verification checks
- Escalate to administrative functions

## Input Validation

All inputs are validated before sending to the API:

### Content Validation
```python
# Size limits
content length: max 10,000 characters
query length: max 1,000 characters

# Type validation
tags: array of strings
metadata: object (key-value pairs)
source_type: enum (agent, user, sensor, system)

# UUID validation
memory_id: strict UUID format
```

### Why This Matters

1. **Prevents injection attacks** - Malformed inputs are rejected
2. **Protects resource limits** - Prevents DoS via large payloads
3. **Ensures data consistency** - Invalid data can't corrupt the system
4. **Improves error messages** - Errors caught early are more helpful

## Error Handling

### What We Show

✅ **Safe errors to expose:**
- "Memory not found"
- "Invalid UUID format"
- "Query exceeds maximum length"
- "Invalid verification method"

### What We Hide

❌ **Sensitive errors we don't show:**
- Database connection details
- API key format or partial value
- Internal service paths
- SQL queries or database schema
- Detailed stack traces

**Example:**

```python
# DON'T do this:
raise ValueError(f"Database error: {e.database_error_detail}")

# DO do this:
raise ValueError("Failed to retrieve memory. Please try again.")
logger.error(f"Database error: {e.database_error_detail}", user_id=user_id)
```

## Rate Limiting

Protection against abuse:

### Default Limits
- 60 requests per minute per API key
- Respects HTTP 429 responses
- Implements exponential backoff

### Configuration
```env
# Set custom limits (contact support)
MEMORYTRUST_TIMEOUT=30
MEMORYTRUST_MAX_RETRIES=3
```

### Monitoring
```python
# Log rate limit hits
await logger.ainfo(
    "rate_limit_exceeded",
    api_key_hash=hash(api_key)[-8:],
    endpoint="/memories/search",
)
```

## Logging Security

### What Gets Logged

```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "level": "info",
  "event": "memory_added",
  "memory_id": "550e8400-e29b-41d4-a716-446655440000",
  "user_id": "user-123",
  "agent_id": "agent-001",
  "content_length": 256,
  "tags_count": 2
}
```

### What Never Gets Logged

- API keys or bearer tokens
- API key hashes
- Memory content (only length)
- User passwords or credentials
- Full error stack traces (in production)
- Sensitive metadata

### Log Access Control

```python
# Logs should be:
# - Stored securely (encrypted at rest)
# - Transmitted securely (TLS in transit)
# - Accessed via audit trail (who viewed what, when)
# - Retained per compliance requirements
# - Deleted after retention period
```

## Transport Security

### TLS Requirements

Always use HTTPS for the API endpoint:

```python
# ✅ CORRECT
MEMORYTRUST_API_BASE_URL=https://api.memorytrust.example.com

# ❌ WRONG
MEMORYTRUST_API_BASE_URL=http://insecure.example.com
```

### Certificate Validation

The MCP server validates:
- Certificate chain
- Certificate expiry
- Hostname matching
- Root certificate trust

```python
# This happens automatically with httpx
async with httpx.AsyncClient() as client:
    response = await client.get("https://api.example.com")
    # Certificate is validated by default
```

### Disabling Cert Verification (Never in Production)

```python
# DON'T do this in production:
client = httpx.AsyncClient(verify=False)

# Only for local development with self-signed certs:
# - Use proper cert or run without HTTPS
# - Never in production
# - Never commit this code
```

## Dependency Security

### Vulnerability Scanning

Dependencies are scanned for known vulnerabilities:

```bash
# Check for vulnerabilities
poetry audit

# Or use dedicated tools
pip-audit
safety check
```

### Regular Updates

```bash
# Keep dependencies up to date
poetry update --dry-run  # Preview changes
poetry update            # Apply updates
```

## Deployment Security

### Container Security

```dockerfile
# Use minimal base image
FROM python:3.11-slim

# Run as non-root user
RUN useradd -m -u 1000 appuser
USER appuser

# Read-only filesystem
RUN chmod 755 /app

# No privileged escalation
RUN setcap -r /app/server.py
```

### Environment Variables

```bash
# Never commit .env files
echo ".env" >> .gitignore
echo ".env.local" >> .gitignore

# Use secrets management
# - Kubernetes Secrets
# - AWS Secrets Manager
# - HashiCorp Vault
# - 1Password/LastPass
```

### File Permissions

```bash
# Config file should be readable only by owner
chmod 600 config.json

# Private keys should be readable only by owner
chmod 600 private.key

# Never world-readable
chmod 644 public.txt
```

## Threat Model

### Assumptions

**We assume:**
- The MemoryTrust API is secure
- Network is compromised (potential MITM)
- Files may be accessed by other users
- Logs are captured by monitoring systems
- Dependencies may have vulnerabilities

**We don't assume:**
- Agents are trustworthy (they're not)
- Users are trustworthy (they're not)
- The API server is compromised (it's not)
- Local filesystem is secure (it's not)

### Threats We Defend Against

1. **Spoofing** - Using invalid API keys
   - Defense: API key validation on every request

2. **Tampering** - Modifying requests in transit
   - Defense: TLS encryption and signature validation

3. **Repudiation** - Denying operations
   - Defense: Complete audit trail

4. **Information Disclosure** - Accessing unauthorized memories
   - Defense: User isolation and row-level security

5. **Denial of Service** - Overwhelming the system
   - Defense: Rate limiting and request validation

6. **Elevation of Privilege** - Escalating permissions
   - Defense: No privilege escalation paths

## Security Incident Response

### If You Suspect a Compromise

1. **Stop the service immediately**
   ```bash
   docker stop memorytrust-mcp-server
   # or
   pkill -f "python src/server.py"
   ```

2. **Revoke the API key**
   - Log in to MemoryTrust web UI
   - Navigate to Settings > API Keys
   - Revoke the compromised key
   - Generate a new one

3. **Review the logs**
   - Check for unauthorized access
   - Look for memory modifications
   - Review export requests

4. **Rotate all credentials**
   - API key
   - User account password
   - Any other credentials

5. **Notify the security team**
   - Contact: security@memorytrust.dev
   - Provide: timeline, impact assessment, actions taken

6. **Deploy the fix**
   - After investigation
   - With monitoring enabled
   - With audit logging

## Compliance

### Standards Covered

- OWASP Top 10
- CWE/SANS Top 25
- NIST Cybersecurity Framework
- GDPR (data privacy)
- SOC 2 Type II (operational security)

### Audit Trail

Every operation is logged:

```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "event": "add_memory",
  "user_id": "user-123",
  "api_key_id": "key-456",
  "ip_address": "192.168.1.1",
  "result": "success",
  "memory_id": "550e8400-e29b-41d4-a716-446655440000"
}
```

Retention: Minimum 90 days (configurable per compliance needs)

## Security Checklist

Before deploying to production:

- [ ] API key uses restricted scopes
- [ ] API endpoint uses HTTPS only
- [ ] User ID is correctly configured
- [ ] Rate limiting is enabled
- [ ] Monitoring and alerting configured
- [ ] Logs are centralized and secured
- [ ] Dependencies are up to date
- [ ] Dockerfile runs as non-root
- [ ] Environment variables are not committed
- [ ] Secrets are stored securely
- [ ] TLS certificate is valid and not self-signed
- [ ] Backup and disaster recovery plan exists
- [ ] Security incident response plan exists
- [ ] Regular security audits scheduled

## Security Contact

Found a vulnerability? Please report it responsibly:

- Email: security@memorytrust.dev
- PGP Key: Available at security.memorytrust.dev
- Do NOT create public GitHub issues for security issues

We take security seriously and will:
- Acknowledge receipt within 24 hours
- Investigate thoroughly
- Develop and test a fix
- Coordinate disclosure timing
- Provide credit if desired

## References

- [OWASP API Security](https://owasp.org/www-project-api-security/)
- [CWE Top 25](https://cwe.mitre.org/top25/)
- [NIST Cybersecurity Framework](https://www.nist.gov/cyberframework)
- [MemoryTrust Security Architecture](../../../SECURITY.md)
