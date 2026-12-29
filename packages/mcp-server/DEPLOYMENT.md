# MemoryTrust MCP Server Deployment Guide

This guide covers deployment scenarios for the MemoryTrust MCP Server.

## Table of Contents

1. [Local Development](#local-development)
2. [Docker Deployment](#docker-deployment)
3. [Production Deployment](#production-deployment)
4. [Claude Desktop Integration](#claude-desktop-integration)
5. [Troubleshooting](#troubleshooting)

## Local Development

### Prerequisites

- Python 3.11+
- Poetry
- MemoryTrust API running locally (or accessible remotely)

### Setup

1. **Install dependencies:**
```bash
cd packages/mcp-server
make install
make dev
```

2. **Configure environment:**
```bash
cp .env.example .env
# Edit .env with your credentials
```

3. **Run the server:**
```bash
make run
```

The server will start and listen on stdio.

4. **Test with example client (in another terminal):**
```bash
make example
```

## Docker Deployment

### Building the Image

```bash
# Build the Docker image
make docker-build

# Or manually
docker build -t memorytrust-mcp-server:latest .
```

### Running Standalone

```bash
docker run -it \
  -e MEMORYTRUST_API_BASE_URL=http://host.docker.internal:8080 \
  -e MEMORYTRUST_API_KEY=your-api-key \
  -e MEMORYTRUST_USER_ID=your-user-id \
  -e MEMORYTRUST_AGENT_ID=agent-001 \
  memorytrust-mcp-server:latest
```

### Using Docker Compose

For local testing with all MemoryTrust services:

```bash
# Start all services
make docker-compose

# View logs
make docker-logs

# Stop services
make docker-compose-down
```

This starts:
- MCP Server on stdio
- MemoryTrust API on port 8080
- PostgreSQL on port 5432
- Redis on port 6379

## Production Deployment

### Architecture Diagram

```
Claude Client
    │
    ├─► MCP Server (Python)
            │
            ├─► MemoryTrust API (HTTP)
                    │
                    ├─► PostgreSQL (Auth, Memories)
                    ├─► Redis (Cache)
                    └─► Kafka (Events)
```

### Kubernetes Deployment

1. **Create Docker image for your registry:**
```bash
docker tag memorytrust-mcp-server:latest \
  registry.example.com/memorytrust-mcp-server:1.0.0

docker push registry.example.com/memorytrust-mcp-server:1.0.0
```

2. **Create Kubernetes deployment (`k8s/deployment.yaml`):**
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: memorytrust-mcp-server
  namespace: memorytrust
spec:
  replicas: 3
  selector:
    matchLabels:
      app: memorytrust-mcp-server
  template:
    metadata:
      labels:
        app: memorytrust-mcp-server
    spec:
      serviceAccountName: memorytrust-mcp-server
      containers:
      - name: mcp-server
        image: registry.example.com/memorytrust-mcp-server:1.0.0
        imagePullPolicy: Always
        env:
        - name: MEMORYTRUST_API_BASE_URL
          value: "http://memorytrust-api:8080"
        - name: MEMORYTRUST_API_KEY
          valueFrom:
            secretKeyRef:
              name: memorytrust-mcp
              key: api-key
        - name: MEMORYTRUST_USER_ID
          valueFrom:
            configMapKeyRef:
              name: memorytrust-mcp
              key: user-id
        - name: MEMORYTRUST_AGENT_ID
          valueFrom:
            configMapKeyRef:
              name: memorytrust-mcp
              key: agent-id
        - name: PYTHONUNBUFFERED
          value: "1"
        livenessProbe:
          exec:
            command:
            - python
            - -c
            - import sys; sys.exit(0)
          initialDelaySeconds: 10
          periodSeconds: 30
        readinessProbe:
          exec:
            command:
            - python
            - -c
            - import sys; sys.exit(0)
          initialDelaySeconds: 5
          periodSeconds: 10
        resources:
          requests:
            memory: "256Mi"
            cpu: "250m"
          limits:
            memory: "512Mi"
            cpu: "500m"
        securityContext:
          readOnlyRootFilesystem: true
          runAsNonRoot: true
          runAsUser: 1000
          allowPrivilegeEscalation: false
---
apiVersion: v1
kind: Service
metadata:
  name: memorytrust-mcp-server
  namespace: memorytrust
spec:
  selector:
    app: memorytrust-mcp-server
  type: ClusterIP
  ports:
  - name: http
    port: 5000
    targetPort: 5000
---
apiVersion: v1
kind: ConfigMap
metadata:
  name: memorytrust-mcp
  namespace: memorytrust
data:
  user-id: "mcp-service"
  agent-id: "mcp-kubernetes"
---
apiVersion: v1
kind: Secret
metadata:
  name: memorytrust-mcp
  namespace: memorytrust
type: Opaque
stringData:
  api-key: "your-api-key-here"
---
apiVersion: v1
kind: ServiceAccount
metadata:
  name: memorytrust-mcp-server
  namespace: memorytrust
```

3. **Deploy to Kubernetes:**
```bash
kubectl apply -f k8s/deployment.yaml

# Verify deployment
kubectl -n memorytrust get pods
kubectl -n memorytrust logs -f deployment/memorytrust-mcp-server
```

### Environment Variables for Production

```env
# API Configuration
MEMORYTRUST_API_BASE_URL=https://api.memorytrust.example.com
MEMORYTRUST_API_KEY=prod-api-key-with-restricted-scopes
MEMORYTRUST_USER_ID=mcp-service-account
MEMORYTRUST_AGENT_ID=agent-prod-001

# Request Configuration
MEMORYTRUST_TIMEOUT=30
MEMORYTRUST_MAX_RETRIES=3
```

### Monitoring and Logging

1. **Enable structured logging:**
```python
# In production, configure log aggregation
# - Datadog
# - ELK Stack
# - CloudWatch
# - Stackdriver

# Logs are output as JSON by default
```

2. **Monitor key metrics:**
- Request latency
- Error rates by operation
- Authorization failures
- Rate limit hits
- Memory allocation

3. **Set up alerts for:**
- Repeated 401 errors (auth issues)
- High error rate (> 5%)
- Timeout errors
- Resource exhaustion

## Claude Desktop Integration

### Installation Steps

1. **Build the MCP server:**
```bash
cd packages/mcp-server
poetry install
```

2. **Create Claude configuration:**

For macOS/Linux, edit `~/.claude/config.json`:
```json
{
  "mcpServers": {
    "memorytrust": {
      "command": "python",
      "args": ["/absolute/path/to/mcp-server/src/server.py"],
      "env": {
        "MEMORYTRUST_API_BASE_URL": "http://localhost:8080",
        "MEMORYTRUST_API_KEY": "your-api-key",
        "MEMORYTRUST_USER_ID": "your-user-id",
        "MEMORYTRUST_AGENT_ID": "claude-desktop"
      }
    }
  }
}
```

For Windows, edit `%APPDATA%\claude\config.json`:
```json
{
  "mcpServers": {
    "memorytrust": {
      "command": "python",
      "args": ["C:\\path\\to\\mcp-server\\src\\server.py"],
      "env": {
        "MEMORYTRUST_API_BASE_URL": "http://localhost:8080",
        "MEMORYTRUST_API_KEY": "your-api-key",
        "MEMORYTRUST_USER_ID": "your-user-id",
        "MEMORYTRUST_AGENT_ID": "claude-desktop"
      }
    }
  }
}
```

3. **Restart Claude Desktop** to load the MCP server.

4. **Verify integration:**
   - Open Claude
   - You should see MemoryTrust tools available
   - Try using them in conversation

### Best Practices

- Use API keys with restricted scopes
- Keep the API base URL pointing to a secure endpoint
- Use unique user IDs per Claude instance
- Monitor Claude's logs for MCP errors
- Update the server regularly

## Troubleshooting

### "Connection refused" error

**Problem:** Cannot connect to MemoryTrust API.

**Solutions:**
1. Verify API URL is correct:
```bash
curl -H "Authorization: Bearer $API_KEY" \
  http://localhost:8080/api/v1/health
```

2. Check if API is running:
```bash
docker ps | grep memorytrust
```

3. Check network connectivity:
```bash
ping api.memorytrust.example.com
```

### "Unauthorized" error

**Problem:** API key is invalid or expired.

**Solutions:**
1. Regenerate API key:
   - Log in to MemoryTrust web UI
   - Go to Settings > API Keys
   - Create new key
   - Update environment variable

2. Verify key format (should start with `sk-`):
```bash
echo $MEMORYTRUST_API_KEY
```

### "Memory not found" error

**Problem:** Tool is trying to access memory from another user.

**Solutions:**
1. Verify memory ID exists in your account:
```bash
curl -H "Authorization: Bearer $API_KEY" \
  http://localhost:8080/api/v1/memories/search?query=test
```

2. Check user ID matches:
```bash
echo "Current user: $MEMORYTRUST_USER_ID"
```

### High memory usage

**Problem:** MCP server consuming too much memory.

**Solutions:**
1. Reduce batch sizes in search/export operations
2. Implement pagination limits
3. Monitor memory leaks:
```bash
docker stats memorytrust-mcp-server
```

### Slow responses

**Problem:** Operations taking too long.

**Solutions:**
1. Check API server performance:
```bash
curl -w "%{time_total}\n" http://localhost:8080/api/v1/health
```

2. Increase timeouts if needed:
```bash
export MEMORYTRUST_TIMEOUT=60
```

3. Check network latency:
```bash
ping api.memorytrust.example.com
```

### Docker build fails

**Problem:** Docker build can't find dependencies.

**Solutions:**
1. Clear Docker cache:
```bash
docker system prune -a
```

2. Rebuild with verbose output:
```bash
docker build -t memorytrust-mcp-server:latest . --progress=plain
```

## Scaling Considerations

### Horizontal Scaling

The MCP server is designed to be stateless and can be scaled horizontally:

- Multiple instances can run simultaneously
- Each instance connects independently to the API
- Use a load balancer to distribute MCP connections
- Monitor per-instance error rates

### Rate Limiting

The server respects MemoryTrust API rate limits:
- 60 requests per minute by default
- Configure higher limits for production
- Contact support for increased limits if needed

### Caching Strategy

For high-volume use cases:
1. Cache search results at the application level
2. Use tags for efficient filtering
3. Batch operations when possible
4. Monitor cache hit rates

## Security Checklist

- [ ] API key uses restricted scopes
- [ ] API key is stored securely (not in code)
- [ ] HTTPS is used for API communication
- [ ] User ID is specific to the deployment
- [ ] Logs don't contain sensitive data
- [ ] MCP server runs with minimal privileges
- [ ] Regular security updates applied
- [ ] Rate limiting is configured
- [ ] Monitoring and alerts are set up
- [ ] Incident response plan in place

## Support

For deployment questions or issues:
- Check logs for error details
- Review the [README.md](README.md) for configuration
- Contact: team@memorytrust.dev
- Documentation: https://docs.memorytrust.dev
