# MemoryTrust MCP Server Configuration Guide

## Overview

The MCP server is configured via environment variables. All configuration is loaded at startup.

## Required Configuration

These environment variables must be set for the server to start:

### MEMORYTRUST_API_BASE_URL

**Description:** Base URL of the MemoryTrust API

**Format:** `https://api.example.com` or `http://localhost:8080`

**Security note:** Must use HTTPS in production

**Example:**
```bash
MEMORYTRUST_API_BASE_URL=https://api.memorytrust.example.com
```

**How to find:**
- Contact your MemoryTrust administrator
- Check deployment documentation
- Verify with `curl https://api.memorytrust.example.com/health`

### MEMORYTRUST_API_KEY

**Description:** API key for authentication

**Format:** `sk-` followed by random characters

**Security note:** 
- Never commit to version control
- Treat like a password
- Rotate every 30-90 days
- Use restricted scopes when possible

**Example:**
```bash
MEMORYTRUST_API_KEY=sk-1234567890abcdefghijklmnopqrstuvwxyz
```

**How to get:**
1. Log in to MemoryTrust web UI
2. Navigate to Settings > API Keys
3. Click "Create New Key"
4. Give it a descriptive name (e.g., "MCP Server - Production")
5. Select desired scopes
6. Copy the key (shown only once)
7. Paste into secure location

### MEMORYTRUST_USER_ID

**Description:** User ID of the account using the MCP server

**Format:** String identifier (e.g., `user-123`, `org-name`)

**Security note:**
- Operations are scoped to this user
- Use separate accounts for different environments
- Consider service accounts for automation

**Example:**
```bash
MEMORYTRUST_USER_ID=user-123
```

**How to find:**
1. Log in to MemoryTrust web UI
2. Navigate to Settings > Profile
3. User ID is displayed prominently
4. Or check API response headers: `X-User-ID`

## Optional Configuration

These environment variables are optional and have sensible defaults:

### MEMORYTRUST_AGENT_ID

**Description:** Agent ID used in memory provenance

**Default:** `agent-001`

**Format:** String identifier

**Purpose:** Identifies which agent created the memory in the audit trail

**Example:**
```bash
MEMORYTRUST_AGENT_ID=claude-desktop-prod
```

**Naming conventions:**
- `agent-001` for single agent
- `claude-desktop-prod` for Claude integration
- `api-service-01` for API integrations
- Include environment: `-prod`, `-staging`, `-dev`

### MEMORYTRUST_TIMEOUT

**Description:** HTTP request timeout in seconds

**Default:** `30`

**Format:** Integer

**When to adjust:**
- Increase if API is slow or geographically distant
- Decrease if you want faster failure detection
- Keep between 10-120 seconds

**Example:**
```bash
MEMORYTRUST_TIMEOUT=60
```

### MEMORYTRUST_MAX_RETRIES

**Description:** Maximum number of retries for failed requests

**Default:** `3`

**Format:** Integer

**When to adjust:**
- Increase for unreliable networks
- Decrease for fast-fail scenarios
- Keep between 1-5

**Example:**
```bash
MEMORYTRUST_MAX_RETRIES=5
```

**Retry strategy:**
- Uses exponential backoff
- Max wait: 10 seconds between retries
- Only retries on network errors, not authorization errors

## Environment-Specific Configurations

### Development

```bash
# .env.development
MEMORYTRUST_API_BASE_URL=http://localhost:8080
MEMORYTRUST_API_KEY=dev-key-12345
MEMORYTRUST_USER_ID=dev-user
MEMORYTRUST_AGENT_ID=agent-dev
MEMORYTRUST_TIMEOUT=30
MEMORYTRUST_MAX_RETRIES=3
```

### Staging

```bash
# .env.staging
MEMORYTRUST_API_BASE_URL=https://api-staging.memorytrust.example.com
MEMORYTRUST_API_KEY=sk-staging-key-here
MEMORYTRUST_USER_ID=staging-user
MEMORYTRUST_AGENT_ID=agent-staging
MEMORYTRUST_TIMEOUT=30
MEMORYTRUST_MAX_RETRIES=3
```

### Production

```bash
# .env.production (use secret management!)
MEMORYTRUST_API_BASE_URL=https://api.memorytrust.example.com
MEMORYTRUST_API_KEY=sk-prod-key-with-restricted-scopes
MEMORYTRUST_USER_ID=mcp-service-prod
MEMORYTRUST_AGENT_ID=agent-prod
MEMORYTRUST_TIMEOUT=45
MEMORYTRUST_MAX_RETRIES=5
```

## Loading Configuration

### Method 1: Environment Variables

```bash
# Set in shell
export MEMORYTRUST_API_BASE_URL=http://localhost:8080
export MEMORYTRUST_API_KEY=sk-...
export MEMORYTRUST_USER_ID=user-123

# Run server
python src/server.py
```

### Method 2: .env File

Create `.env` file:
```bash
# .env
MEMORYTRUST_API_BASE_URL=http://localhost:8080
MEMORYTRUST_API_KEY=sk-...
MEMORYTRUST_USER_ID=user-123
```

The server automatically loads `.env` on startup.

### Method 3: Docker

```bash
docker run -it \
  -e MEMORYTRUST_API_BASE_URL=http://localhost:8080 \
  -e MEMORYTRUST_API_KEY=sk-... \
  -e MEMORYTRUST_USER_ID=user-123 \
  memorytrust-mcp-server:latest
```

### Method 4: Docker Compose

Edit `docker-compose.yml`:
```yaml
services:
  mcp-server:
    environment:
      MEMORYTRUST_API_BASE_URL: http://api:8080
      MEMORYTRUST_API_KEY: sk-...
      MEMORYTRUST_USER_ID: user-123
```

### Method 5: Kubernetes

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: memorytrust-config
data:
  API_BASE_URL: https://api.memorytrust.example.com
  AGENT_ID: agent-prod
---
apiVersion: v1
kind: Secret
metadata:
  name: memorytrust-secrets
type: Opaque
stringData:
  API_KEY: sk-...
  USER_ID: user-123
---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: mcp-server
spec:
  template:
    spec:
      containers:
      - name: mcp
        env:
        - name: MEMORYTRUST_API_BASE_URL
          valueFrom:
            configMapKeyRef:
              name: memorytrust-config
              key: API_BASE_URL
        - name: MEMORYTRUST_API_KEY
          valueFrom:
            secretKeyRef:
              name: memorytrust-secrets
              key: API_KEY
        - name: MEMORYTRUST_USER_ID
          valueFrom:
            secretKeyRef:
              name: memorytrust-secrets
              key: USER_ID
        - name: MEMORYTRUST_AGENT_ID
          valueFrom:
            configMapKeyRef:
              name: memorytrust-config
              key: AGENT_ID
```

## Configuration Validation

The server validates configuration on startup:

```bash
$ python src/server.py
Configuration error: MEMORYTRUST_API_BASE_URL environment variable is required
```

**Common validation errors:**

| Error | Solution |
|-------|----------|
| `api_base_url is required` | Set `MEMORYTRUST_API_BASE_URL` |
| `api_key is required` | Set `MEMORYTRUST_API_KEY` |
| `user_id is required` | Set `MEMORYTRUST_USER_ID` |

## Verifying Configuration

After starting the server, verify it's working:

```bash
# In another terminal, run example client
python example_client.py

# Or test with curl
curl -X POST http://localhost:8080/api/v1/memories \
  -H "Authorization: Bearer $MEMORYTRUST_API_KEY" \
  -H "X-User-ID: $MEMORYTRUST_USER_ID" \
  -H "X-Agent-ID: agent-001" \
  -H "Content-Type: application/json" \
  -d '{"agent_id": "agent-001", "content": "test"}'
```

## Security Best Practices

1. **Never commit secrets**
   ```bash
   # Add to .gitignore
   .env
   .env.local
   .env.*.local
   config.local.json
   ```

2. **Use strong API keys**
   - Generated cryptographically
   - At least 32 characters
   - Complex characters (letters, numbers, symbols)
   - Unique per environment

3. **Rotate keys regularly**
   ```bash
   # Mark in calendar for monthly rotation
   # 1. Generate new key in web UI
   # 2. Update environment variable
   # 3. Restart service
   # 4. Verify functionality
   # 5. Delete old key
   ```

4. **Use different accounts per environment**
   - Production: `mcp-service-prod`
   - Staging: `mcp-service-staging`
   - Development: `dev-user`

5. **Monitor for misuse**
   - Check API usage dashboard
   - Alert on unusual patterns
   - Review access logs regularly

## Troubleshooting Configuration

### "Connection refused"

**Problem:** Cannot reach the API

**Check:**
```bash
# Verify endpoint is correct
echo $MEMORYTRUST_API_BASE_URL

# Test connectivity
curl -v $MEMORYTRUST_API_BASE_URL/api/v1/health
```

### "Unauthorized"

**Problem:** API key is invalid

**Check:**
```bash
# Verify key format
echo $MEMORYTRUST_API_KEY | head -c 3  # Should print "sk-"

# Regenerate key in web UI if needed
```

### "User not found"

**Problem:** User ID doesn't exist

**Check:**
```bash
# Log in to web UI
# Settings > Profile
# Copy correct User ID

echo $MEMORYTRUST_USER_ID  # Verify it matches
```

### "Timeout"

**Problem:** Requests are too slow

**Solutions:**
```bash
# Increase timeout
export MEMORYTRUST_TIMEOUT=60

# Or check API performance
curl -w "@curl-format.txt" -o /dev/null -s $MEMORYTRUST_API_BASE_URL/health
```

## Advanced Configuration

### Behind a Proxy

```bash
# HTTP proxy
export HTTP_PROXY=http://proxy.example.com:8080
export HTTPS_PROXY=https://proxy.example.com:8080

# Proxy authentication
export PROXY_USER=username
export PROXY_PASS=password
```

### Custom Certificates

```bash
# For self-signed certificates (development only!)
# Not recommended for production

# Option 1: Trust the certificate
export SSL_CERT_FILE=/path/to/cert.pem

# Option 2: Disable verification (INSECURE!)
# Not supported - use proper certificates
```

### Logging Configuration

```bash
# Enable debug logging
export LOG_LEVEL=DEBUG

# JSON output
export LOG_FORMAT=json

# File output
export LOG_FILE=/var/log/mcp-server.log
```

## Configuration Reference

| Variable | Required | Default | Type | Min | Max |
|----------|----------|---------|------|-----|-----|
| MEMORYTRUST_API_BASE_URL | Yes | - | String | - | - |
| MEMORYTRUST_API_KEY | Yes | - | String | - | - |
| MEMORYTRUST_USER_ID | Yes | - | String | - | - |
| MEMORYTRUST_AGENT_ID | No | agent-001 | String | - | - |
| MEMORYTRUST_TIMEOUT | No | 30 | Integer | 10 | 120 |
| MEMORYTRUST_MAX_RETRIES | No | 3 | Integer | 1 | 5 |

## Need Help?

- Documentation: https://docs.memorytrust.dev
- Support: team@memorytrust.dev
- Issues: https://github.com/memorytrust/mcp-server/issues
