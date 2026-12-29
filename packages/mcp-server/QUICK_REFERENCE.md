# MemoryTrust MCP Server - Quick Reference

## Project Structure

```
packages/mcp-server/
├── src/
│   ├── __init__.py                    # Package entry point
│   └── server.py                      # Main server (748 lines, production-ready)
├── tests/
│   ├── __init__.py                    # Test package
│   └── test_mcp_server.py             # Comprehensive tests (350+ lines)
├── example_client.py                  # Example usage (355 lines)
├── pyproject.toml                     # Poetry configuration
├── Dockerfile                         # Production Docker image
├── docker-compose.yml                 # Local development stack
├── Makefile                           # Development commands
├── README.md                          # User documentation
├── DEPLOYMENT.md                      # Deployment guide
├── SECURITY.md                        # Security architecture
├── CONFIG.md                          # Configuration guide
├── IMPLEMENTATION.md                  # Technical details
├── BUILD_SUMMARY.md                   # Build overview
├── QUICK_REFERENCE.md                 # This file
├── .env.example                       # Environment template
└── .gitignore                         # Git ignore rules
```

## Available Commands

```bash
# Development
make install          # Install dependencies
make dev              # Install with dev dependencies
make run              # Run server locally
make example          # Run example client

# Testing
make test             # Run all tests
make test-cov         # Run with coverage report
make test-watch       # Watch mode

# Code Quality
make lint             # Run linters
make format           # Format code
make check            # Full code quality check

# Docker
make docker-build     # Build Docker image
make docker-run       # Run Docker container
make docker-compose   # Start services with docker-compose
make docker-logs      # View Docker logs

# Other
make build            # Build distribution package
make clean            # Clean build artifacts
make help             # Show all commands
```

## Configuration Environment Variables

| Variable | Required | Default | Example |
|----------|----------|---------|---------|
| MEMORYTRUST_API_BASE_URL | Yes | - | http://localhost:8080 |
| MEMORYTRUST_API_KEY | Yes | - | sk-1234567890... |
| MEMORYTRUST_USER_ID | Yes | - | user-123 |
| MEMORYTRUST_AGENT_ID | No | agent-001 | claude-prod |
| MEMORYTRUST_TIMEOUT | No | 30 | 60 |
| MEMORYTRUST_MAX_RETRIES | No | 3 | 5 |

## MCP Tools Reference

### 1. add_memory
Create a new memory with provenance tracking.

**Input:**
- `content` (string, required): Memory content (max 10,000 chars)
- `tags` (array, optional): Categorization tags
- `source_type` (string, optional): agent/user/sensor/system
- `metadata` (object, optional): Additional data

**Output:**
- `success`: boolean
- `memory_id`: UUID
- `status`: CANDIDATE/ACTIVE/etc.

### 2. search_memories
Search for memories with filtering and pagination.

**Input:**
- `query` (string, required): Search query (max 1,000 chars)
- `tags` (array, optional): Filter by tags
- `limit` (integer, optional): 1-100, default 10
- `offset` (integer, optional): Pagination offset
- `status` (string, optional): Filter by status

**Output:**
- `success`: boolean
- `total`: Number of results
- `memories`: Array of memory objects

### 3. get_memory
Retrieve a specific memory by ID.

**Input:**
- `memory_id` (string, required): UUID of memory

**Output:**
- `success`: boolean
- `memory`: Full memory object

### 4. verify_memory
Verify memory integrity and get trust score.

**Input:**
- `memory_id` (string, required): UUID of memory
- `method` (string, optional): Verification method

**Output:**
- `success`: boolean
- `is_valid`: boolean
- `trust_score`: 0.0-1.0
- `trust_level`: CRITICAL/HIGH/MEDIUM/LOW

### 5. list_conflicts
List conflicted memories for the user.

**Input:**
- `limit` (integer, optional): 1-100, default 20
- `offset` (integer, optional): Pagination offset

**Output:**
- `success`: boolean
- `total`: Number of conflicts
- `conflicts`: Array of conflict objects

### 6. export_memories
Export memories with audit trail.

**Input:**
- `format` (string, optional): json/csv, default json
- `include_history` (boolean, optional): Include changes, default true
- `tags` (array, optional): Filter by tags

**Output:**
- `success`: boolean
- `export_id`: Export UUID
- `download_url`: Where to download

## Quick Start

### 1. Setup
```bash
cd packages/mcp-server
make install
cp .env.example .env
# Edit .env with your credentials
```

### 2. Run
```bash
# Terminal 1: Start server
make run

# Terminal 2: Test with example
make example
```

### 3. Integrate with Claude
Edit `~/.claude/config.json`:
```json
{
  "mcpServers": {
    "memorytrust": {
      "command": "python",
      "args": ["/path/to/src/server.py"],
      "env": {
        "MEMORYTRUST_API_BASE_URL": "http://localhost:8080",
        "MEMORYTRUST_API_KEY": "your-api-key",
        "MEMORYTRUST_USER_ID": "your-user-id"
      }
    }
  }
}
```

## Documentation Map

| File | Purpose | Audience |
|------|---------|----------|
| README.md | Complete user guide | Users |
| CONFIG.md | Configuration options | Operators |
| DEPLOYMENT.md | How to deploy | DevOps |
| SECURITY.md | Security architecture | Security team |
| IMPLEMENTATION.md | Technical details | Developers |
| BUILD_SUMMARY.md | Build overview | Everyone |
| QUICK_REFERENCE.md | This file | Quick lookup |

## Security Guarantees

✅ **No governance bypass** - All operations authorized by API
✅ **User isolation** - Operations scoped to authenticated user
✅ **Input validation** - All inputs checked before processing
✅ **Error containment** - Sensitive data never exposed
✅ **Audit trail** - All operations logged for compliance

## Common Tasks

### Add a Memory
```python
result = await client.add_memory(
    content="User prefers concise responses",
    tags=["preferences"],
    source_type="agent"
)
```

### Search Memories
```python
result = await client.search_memories(
    query="user preferences",
    tags=["preferences"],
    limit=10
)
```

### Verify Memory
```python
result = await client.verify_memory(
    memory_id="550e8400-e29b-41d4-a716-446655440000",
    method="CRYPTOGRAPHIC"
)
```

### Export Memories
```python
result = await client.export_memories(
    format="json",
    include_history=True
)
```

## Troubleshooting

| Problem | Solution |
|---------|----------|
| "Unauthorized" | Check MEMORYTRUST_API_KEY |
| "Resource not found" | Verify memory_id exists |
| "Connection refused" | Verify MEMORYTRUST_API_BASE_URL |
| "Rate limit exceeded" | Reduce request frequency |
| "Timeout" | Increase MEMORYTRUST_TIMEOUT |

See DEPLOYMENT.md for detailed troubleshooting.

## Support

- Documentation: https://docs.memorytrust.dev
- Email: team@memorytrust.dev
- GitHub: https://github.com/memorytrust/mcp-server
- Security: security@memorytrust.dev

## Key Files

| File | Lines | Purpose |
|------|-------|---------|
| src/server.py | 748 | Main server implementation |
| example_client.py | 355 | Example usage |
| tests/test_mcp_server.py | 350+ | Test suite |
| README.md | 9.2 KB | User guide |
| DEPLOYMENT.md | 10.4 KB | Deployment guide |
| SECURITY.md | 10.9 KB | Security docs |

## Deployment

### Development
```bash
make docker-compose
```

### Docker
```bash
make docker-build
make docker-run
```

### Kubernetes
See DEPLOYMENT.md for manifest examples.

## Status

✅ Complete and production-ready
✅ All 6 tools implemented
✅ Comprehensive documentation
✅ Security guarantees met
✅ Tests included
✅ Examples provided

---

For complete information, see the full documentation files.
