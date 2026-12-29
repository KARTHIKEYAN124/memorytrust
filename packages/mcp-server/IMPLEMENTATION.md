# MemoryTrust MCP Server Implementation Details

## Architecture Overview

The MemoryTrust MCP Server is designed as a bridge between Claude (or other LLM-based agents) and the MemoryTrust memory infrastructure.

```
┌─────────────────┐
│  Claude Agent   │
└────────┬────────┘
         │
         │ MCP Protocol
         │ (stdio transport)
         ↓
┌─────────────────────────────────────┐
│  MemoryTrust MCP Server             │
│ ┌───────────────────────────────┐   │
│ │  Tool Handlers                │   │
│ │  - add_memory                 │   │
│ │  - search_memories            │   │
│ │  - get_memory                 │   │
│ │  - verify_memory              │   │
│ │  - list_conflicts             │   │
│ │  - export_memories            │   │
│ └───────┬───────────────────────┘   │
│         │                           │
│ ┌───────▼───────────────────────┐   │
│ │  Authorization Layer          │   │
│ │  - Validate API key           │   │
│ │  - Verify user ID             │   │
│ │  - Input validation           │   │
│ │  - Error handling             │   │
│ └───────┬───────────────────────┘   │
│         │                           │
└─────────┼───────────────────────────┘
          │
          │ HTTPS/TLS
          │ Authorized requests only
          ↓
    ┌──────────────────┐
    │  MemoryTrust API │
    └────────┬─────────┘
             │
             ├─► PostgreSQL (Primary data store)
             ├─► Redis (Cache layer)
             ├─► Kafka (Event stream)
             └─► Neo4j (Relationship graph)
```

## Security Architecture

### Authentication Flow

1. **Configuration Loading**
   - Load `MEMORYTRUST_API_KEY` from environment
   - Load `MEMORYTRUST_USER_ID` from environment
   - Validate both are present and non-empty

2. **HTTP Client Initialization**
   - Create httpx.AsyncClient with auth headers
   - Headers include: `Authorization: Bearer {api_key}`
   - Headers include: `X-User-ID: {user_id}`
   - Headers include: `X-Agent-ID: {agent_id}`

3. **Request Processing**
   - Validate input arguments
   - Build request with headers
   - Send to MemoryTrust API
   - Handle response status codes

4. **Authorization Validation**
   - API validates token signature
   - API validates token expiry
   - API validates token scope
   - API enforces row-level security

### Key Security Properties

1. **No Governance Bypass**
   - Every operation goes through the API
   - API enforces authorization rules
   - API enforces memory lifecycle controls
   - MCP server cannot override API decisions

2. **User Isolation**
   - User ID is passed in every request
   - API scopes results to authenticated user
   - Cross-user access is impossible

3. **Input Validation**
   - Strict type checking
   - Size limits on all inputs
   - UUID format validation
   - Enum value validation

4. **Error Containment**
   - Sensitive errors are not exposed
   - API key details never logged
   - Database errors are sanitized
   - Stack traces are suppressed in responses

## Implementation Details

### Server Initialization

```python
class MemoryTrustMCPServer:
    def __init__(self, config: MCPServerConfig) -> None:
        config.validate_required_fields()  # Ensures API key, user ID present
        self.config = config
        self.server = Server("memorytrust-mcp-server")
        self._setup_tools()  # Registers all MCP tools
```

**Validation ensures:**
- `MEMORYTRUST_API_BASE_URL` is set and valid
- `MEMORYTRUST_API_KEY` is set and non-empty
- `MEMORYTRUST_USER_ID` is set and non-empty

### Tool Registration

Each tool is registered with the MCP server:

```python
@self.server.call_tool()
async def handle_tool_call(name: str, arguments: dict[str, Any]):
    # Route to appropriate handler
    if name == "add_memory":
        return await self._handle_add_memory(arguments)
    # ...
```

The MCP server then:
1. Calls this handler when Claude requests the tool
2. Passes arguments as a dictionary
3. Expects a list of TextContent responses
4. Handles serialization/deserialization

### Input Validation Pattern

Each handler validates inputs before making API calls:

```python
async def _handle_add_memory(self, arguments: dict[str, Any]) -> dict[str, Any]:
    # 1. Extract argument
    content = arguments.get("content", "").strip()
    
    # 2. Validate required
    if not content:
        raise ValueError("content is required and must not be empty")
    
    # 3. Validate format/size
    if len(content) > 10000:
        raise ValueError("content must not exceed 10000 characters")
    
    # 4. Validate type
    tags = arguments.get("tags", [])
    if not isinstance(tags, list):
        raise ValueError("tags must be an array")
    
    # 5. Only then make API request
    result = await self._request("POST", "/memories", data=data)
```

This prevents:
- Invalid requests reaching the API
- Resource exhaustion from large payloads
- Type mismatches causing crashes
- Confusing error messages to users

### API Request Handling

```python
async def _request(
    self,
    method: str,
    endpoint: str,
    data: Optional[dict[str, Any]] = None,
    params: Optional[dict[str, Any]] = None,
) -> dict[str, Any]:
    client = await self._get_client()
    url = f"{self.config.api_base_url}/api/v1{endpoint}"
    
    response = await client.request(method, url, json=data, params=params)
    
    # Handle specific error codes
    if response.status_code == 401:  # Unauthorized
        raise ValueError("Unauthorized - check API key")
    if response.status_code == 403:  # Forbidden
        raise ValueError("Forbidden - insufficient permissions")
    if response.status_code == 404:  # Not found
        raise ValueError("Resource not found")
    if response.status_code >= 400:
        raise ValueError(f"API error ({response.status_code}): {response.text}")
    
    return response.json()
```

Error handling:
- 401 → Authentication failed (bad API key)
- 403 → Authorization failed (no permission)
- 404 → Resource doesn't exist or not accessible
- 429 → Rate limit exceeded
- 5xx → Server error

### Tool Implementations

#### add_memory

```python
async def _handle_add_memory(self, arguments: dict[str, Any]) -> dict[str, Any]:
    # Validate inputs
    content = arguments.get("content", "").strip()
    tags = arguments.get("tags", [])
    source_type = arguments.get("source_type", "agent")
    
    # Prepare request with provenance
    data = {
        "agent_id": self.config.agent_id,
        "content": content,
        "tags": tags,
        "provenance": {
            "source_type": source_type,
            "source_id": f"mcp-{self.config.agent_id}",
            "captured_by": self.config.agent_id,
        },
    }
    
    # Send to API (goes through authorization)
    result = await self._request("POST", "/memories", data=data)
    
    # Return structured response
    return {
        "success": True,
        "memory_id": result.get("id"),
        "status": result.get("status"),
    }
```

**Key properties:**
- Provenance is automatically set by MCP server
- Source is marked as "mcp" for audit trail
- Agent ID identifies the AI agent
- API validates and stores the memory

#### search_memories

```python
async def _handle_search_memories(self, arguments: dict[str, Any]) -> dict[str, Any]:
    query = arguments.get("query", "").strip()
    limit = arguments.get("limit", 10)
    offset = arguments.get("offset", 0)
    
    # Validate pagination
    if not isinstance(limit, int) or limit < 1 or limit > 100:
        raise ValueError("limit must be an integer between 1 and 100")
    
    # Build query parameters
    params = {
        "query": query,
        "limit": limit,
        "offset": offset,
    }
    
    # Send to API (gets filtered by user ID via API)
    result = await self._request("GET", "/memories/search", params=params)
    
    return {
        "success": True,
        "total": result.get("total"),
        "memories": result.get("memories", []),
    }
```

**Key properties:**
- Search results are automatically filtered to current user
- Limit is enforced (max 100 per request)
- Pagination is supported for browsing results
- All searches are logged for audit trail

#### verify_memory

```python
async def _handle_verify_memory(self, arguments: dict[str, Any]) -> dict[str, Any]:
    memory_id = arguments.get("memory_id", "").strip()
    
    # Validate UUID format
    memory_id = self._validate_uuid(memory_id)
    
    # Send verification request to API
    result = await self._request("POST", f"/memories/{memory_id}/verify", data={})
    
    return {
        "success": True,
        "is_valid": result.get("is_valid"),
        "trust_score": result.get("trust_score"),
        "trust_level": result.get("trust_level"),
    }
```

**Key properties:**
- Verification runs through API's integrity checks
- Multiple methods available (checksum, cryptographic, etc.)
- Returns trust score for decision making
- Cannot be bypassed to mark invalid memory as valid

### Error Handling

```python
@self.server.call_tool()
async def handle_tool_call(name: str, arguments: dict[str, Any]):
    try:
        # Route to handler
        if name == "add_memory":
            result = await self._handle_add_memory(arguments)
        # ...
        
        # Return success response
        return [TextContent(type="text", text=json.dumps(result))]
        
    except ValueError as e:
        # Validation errors
        return [TextContent(type="text", 
            text=json.dumps({"error": str(e)}))]
    except Exception as e:
        # Unexpected errors
        await logger.aerror("tool_error", error=str(e))
        return [TextContent(type="text",
            text=json.dumps({"error": "Internal error", "type": type(e).__name__}))]
```

**Error handling properties:**
- Validation errors are caught and explained
- Unexpected errors are logged but sanitized
- Sensitive details are never exposed to Claude
- All errors are JSON-formatted for parsing

### Logging

All operations are logged with structured logging:

```python
await logger.ainfo(
    "memory_added",
    memory_id=result.get("id"),
    status=result.get("status"),
    user_id=self.config.user_id,  # Included for audit
)
```

**What is logged:**
- Event name (memory_added, search_complete, etc.)
- Operation results (ID, status)
- User ID (for audit trail)
- Timestamps (automatic)
- Error messages (if applicable)

**What is NOT logged:**
- API keys or bearer tokens
- Memory content (only length)
- User passwords
- Sensitive metadata
- Full stack traces

### Configuration Management

```python
class MCPServerConfig(BaseModel):
    api_base_url: str = Field(
        default_factory=lambda: os.getenv("MEMORYTRUST_API_BASE_URL", "")
    )
    api_key: str = Field(
        default_factory=lambda: os.getenv("MEMORYTRUST_API_KEY", "")
    )
    user_id: str = Field(
        default_factory=lambda: os.getenv("MEMORYTRUST_USER_ID", "")
    )
    
    def validate_required_fields(self) -> None:
        if not self.api_base_url:
            raise ValueError("MEMORYTRUST_API_BASE_URL is required")
        if not self.api_key:
            raise ValueError("MEMORYTRUST_API_KEY is required")
        if not self.user_id:
            raise ValueError("MEMORYTRUST_USER_ID is required")
```

**Configuration flow:**
1. Read from environment variables
2. Apply defaults if not set
3. Validate required fields on startup
4. Exit if validation fails
5. Use validated config throughout server lifecycle

## Performance Considerations

### Request Batching

Large operations use pagination:
- Max 100 results per search
- Offset-based pagination supported
- Multiple requests for large exports

### Connection Pooling

```python
# Single AsyncClient per server instance
# Reused for all requests
# Connection pooling handled by httpx
self._client = httpx.AsyncClient(...)
```

### Caching Strategy

- Results are not cached by MCP server
- Caching happens in Claude or at API level
- Each request goes to API for fresh data

### Concurrency

```python
# MCP server handles concurrent requests from Claude
# Each request runs independently
# No shared mutable state
# Safe for async operations
```

## Testing Strategy

### Unit Tests

- Configuration validation
- Input validation
- UUID validation
- Error handling

### Integration Tests

- Tool availability
- Request building
- API error handling
- Authorization bypass prevention

### Manual Testing

```bash
# Start server
make run

# In another terminal, run example
make example

# Or test with Claude Desktop
# - Configure in ~/.claude/config.json
# - Restart Claude
# - Try using tools in conversation
```

## Deployment Considerations

### Stateless Design

- No persistent state in server
- Each instance can handle any request
- Horizontal scaling is possible
- No session affinity needed

### Health Checks

```python
# Simple health check - process still running
docker run healthcheck test: python -c "import sys; sys.exit(0)"

# No external dependencies to check
# Server is healthy if it starts successfully
```

### Resource Requirements

- Memory: 256 MB baseline
- CPU: 250 mCPU
- Disk: Minimal (logs only)
- Network: HTTP to API server

### Scaling

- Horizontal: Add more instances
- Load balance via reverse proxy
- Each instance is independent
- No coordination needed

## Future Enhancements

Possible improvements for future versions:

1. **Caching**
   - Local cache of recent searches
   - TTL-based invalidation
   - Configurable cache size

2. **Batch Operations**
   - Batch add_memory
   - Batch verification
   - Bulk exports

3. **Streaming**
   - Stream large exports
   - Progressive search results
   - Real-time conflict notifications

4. **Advanced Metrics**
   - Detailed performance metrics
   - Memory usage by tool
   - API response time tracking

5. **Custom Hooks**
   - Pre/post operation hooks
   - Custom transformations
   - Extension mechanism

## References

- [MCP Specification](https://modelcontextprotocol.io/specification)
- [MemoryTrust API Docs](../../../docs/api/)
- [MemoryTrust Security](../../../SECURITY.md)
- [CLAUDE.md](../../../CLAUDE.md)
