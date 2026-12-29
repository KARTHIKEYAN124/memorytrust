# MemoryTrust MCP Server

A Model Context Protocol (MCP) server for MemoryTrust that enables Claude and other LLM-based agents to securely manage AI memory with provenance tracking and governance controls.

## Overview

The MemoryTrust MCP Server bridges Claude and other AI agents with the MemoryTrust memory infrastructure. All operations are authenticated through the MemoryTrust API and enforce the same authorization controls as direct API calls.

**Security Guarantee:** No agent can bypass memory governance controls. All tool calls go through the MemoryTrust API authorization layer.

## Features

### Available Tools

#### 1. `add_memory`
Add a new memory with provenance tracking.

**Parameters:**
- `content` (string, required): The memory content (max 10,000 characters)
- `tags` (array, optional): Tags for categorization
- `source_type` (string, optional): Type of source - `agent`, `user`, `sensor`, `system` (default: `agent`)
- `metadata` (object, optional): Additional metadata

**Example:**
```json
{
  "tool": "add_memory",
  "arguments": {
    "content": "User prefers concise responses with examples",
    "tags": ["user-preference", "communication"],
    "source_type": "agent",
    "metadata": {"context": "conversation-123"}
  }
}
```

#### 2. `search_memories`
Search for memories matching a query.

**Parameters:**
- `query` (string, required): Search query (max 1,000 characters)
- `tags` (array, optional): Filter by tags
- `limit` (integer, optional): Results per page (1-100, default: 10)
- `offset` (integer, optional): Pagination offset (default: 0)
- `status` (string, optional): Filter by status (ACTIVE, CONTESTED, SUPERSEDED, etc.)

**Example:**
```json
{
  "tool": "search_memories",
  "arguments": {
    "query": "user preferences",
    "tags": ["user-preference"],
    "limit": 20,
    "status": "ACTIVE"
  }
}
```

#### 3. `get_memory`
Retrieve a specific memory by ID.

**Parameters:**
- `memory_id` (string, required): UUID of the memory

**Example:**
```json
{
  "tool": "get_memory",
  "arguments": {
    "memory_id": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

#### 4. `verify_memory`
Verify memory integrity and validity.

**Parameters:**
- `memory_id` (string, required): UUID of the memory to verify
- `method` (string, optional): Verification method - `CHECKSUM`, `CRYPTOGRAPHIC`, `WITNESS`, `SOURCE_VALIDATION`, `TEMPORAL_CONSISTENCY`, `PATTERN_ANALYSIS`

**Example:**
```json
{
  "tool": "verify_memory",
  "arguments": {
    "memory_id": "550e8400-e29b-41d4-a716-446655440000",
    "method": "CRYPTOGRAPHIC"
  }
}
```

#### 5. `list_conflicts`
List conflicted memories for the current user.

**Parameters:**
- `limit` (integer, optional): Results per page (1-100, default: 20)
- `offset` (integer, optional): Pagination offset (default: 0)

**Example:**
```json
{
  "tool": "list_conflicts",
  "arguments": {
    "limit": 20,
    "offset": 0
  }
}
```

#### 6. `export_memories`
Export memories with audit trail for compliance.

**Parameters:**
- `format` (string, optional): Export format - `json` or `csv` (default: `json`)
- `include_history` (boolean, optional): Include modification history (default: true)
- `tags` (array, optional): Export only memories with these tags

**Example:**
```json
{
  "tool": "export_memories",
  "arguments": {
    "format": "json",
    "include_history": true,
    "tags": ["important"]
  }
}
```

## Installation

### Prerequisites

- Python 3.11 or higher
- Poetry (or pip)
- Valid MemoryTrust API credentials

### Local Setup

1. **Clone and navigate to the directory:**
```bash
cd packages/mcp-server
```

2. **Install dependencies using Poetry:**
```bash
poetry install
```

Or with pip:
```bash
pip install -e .
```

3. **Configure environment variables:**
```bash
cp .env.example .env
```

Edit `.env` with your credentials:
```env
MEMORYTRUST_API_BASE_URL=http://localhost:8080
MEMORYTRUST_API_KEY=your-api-key-here
MEMORYTRUST_USER_ID=your-user-id
MEMORYTRUST_AGENT_ID=agent-001
```

### Configuration

The MCP server is configured via environment variables:

| Variable | Required | Default | Description |
|----------|----------|---------|-------------|
| `MEMORYTRUST_API_BASE_URL` | Yes | `http://localhost:8080` | Base URL of the MemoryTrust API |
| `MEMORYTRUST_API_KEY` | Yes | - | API key for authentication |
| `MEMORYTRUST_USER_ID` | Yes | - | User ID making requests |
| `MEMORYTRUST_AGENT_ID` | No | `agent-001` | Agent ID for memory operations |

## Running the Server

### Direct Execution

```bash
# Using Poetry
poetry run python src/server.py

# Or directly with Python
python src/server.py
```

### With Docker

```bash
# Build the image
docker build -t memorytrust-mcp-server .

# Run the container
docker run -it \
  -e MEMORYTRUST_API_BASE_URL=http://host.docker.internal:8080 \
  -e MEMORYTRUST_API_KEY=your-api-key \
  -e MEMORYTRUST_USER_ID=your-user-id \
  -e MEMORYTRUST_AGENT_ID=agent-001 \
  memorytrust-mcp-server
```

## Integration with Claude

### Using with Claude Desktop

1. **Add to Claude's configuration:**

Edit `~/.claude/config.json` (or create it):

```json
{
  "mcpServers": {
    "memorytrust": {
      "command": "python",
      "args": ["/path/to/mcp-server/src/server.py"],
      "env": {
        "MEMORYTRUST_API_BASE_URL": "http://localhost:8080",
        "MEMORYTRUST_API_KEY": "your-api-key",
        "MEMORYTRUST_USER_ID": "your-user-id",
        "MEMORYTRUST_AGENT_ID": "claude-001"
      }
    }
  }
}
```

2. **Restart Claude Desktop** to load the MCP server.

3. **Claude will now have access to MemoryTrust tools.**

### Using with Claude via API

If using Claude via the API, integrate the MCP server into your application:

```python
from mcp.client.stdio import StdioMCPClient

async def run():
    async with StdioMCPClient(
        command="python",
        args=["/path/to/mcp-server/src/server.py"],
        env={
            "MEMORYTRUST_API_BASE_URL": "http://localhost:8080",
            "MEMORYTRUST_API_KEY": "your-api-key",
            "MEMORYTRUST_USER_ID": "your-user-id",
        }
    ) as client:
        # Use MemoryTrust tools through Claude
        pass
```

## Example Client

See `example_client.py` for a complete example of:
- Connecting to the MCP server
- Adding memories
- Searching memories
- Verifying memory integrity
- Handling errors

Run the example:
```bash
poetry run python example_client.py
```

## Security Considerations

### Authorization

- All operations require valid MemoryTrust API credentials
- API keys are verified on every request
- User ID must be set in environment
- Operations are scoped to the authenticated user

### Input Validation

- All string inputs are validated and sanitized
- UUID formats are strictly checked
- Request sizes are limited to prevent abuse
- Tags and metadata are validated

### Rate Limiting

- Subject to MemoryTrust API rate limits
- 60 requests per minute by default
- Rate limit errors are properly handled

### Logging

- All tool calls are logged with structured logging
- Sensitive data (API keys) are never logged
- Errors include full context for debugging
- Logs can be redirected to centralized systems

## Troubleshooting

### "Unauthorized - check API key"

**Issue:** The API key is invalid or expired.

**Solution:**
1. Verify the API key in `.env`
2. Check that the key hasn't expired
3. Generate a new key if necessary

### "Resource not found"

**Issue:** The memory ID or resource doesn't exist.

**Solution:**
1. Verify the memory ID is correct
2. Check that you have access to the memory
3. Try searching for memories instead

### "Rate limit exceeded"

**Issue:** Too many requests in a short time.

**Solution:**
1. Reduce the frequency of requests
2. Increase delays between batch operations
3. Contact support for higher rate limits

### Connection errors

**Issue:** Cannot connect to MemoryTrust API.

**Solution:**
1. Verify the API base URL is correct
2. Check network connectivity
3. Ensure the MemoryTrust service is running
4. Check firewall/proxy settings

## Development

### Running Tests

```bash
poetry run pytest
```

### Code Quality

```bash
# Format code
poetry run black src

# Lint
poetry run ruff check src

# Type checking
poetry run mypy src
```

### Building for Distribution

```bash
poetry build
```

## API Reference

### Response Format

All tool responses follow this format:

```json
{
  "success": true,
  "data": {},
  "timestamp": "2024-01-15T10:30:00Z"
}
```

### Error Format

Errors return:

```json
{
  "error": "Error message",
  "type": "ErrorType"
}
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests
5. Submit a pull request

## License

MIT License - See LICENSE file for details

## Support

For issues, feature requests, or questions:
- GitHub Issues: [memorytrust-mcp-server](https://github.com/memorytrust/mcp-server/issues)
- Email: team@memorytrust.dev
- Docs: [docs.memorytrust.dev](https://docs.memorytrust.dev)

## Related Resources

- [MemoryTrust Documentation](https://docs.memorytrust.dev)
- [MCP Specification](https://modelcontextprotocol.io)
- [Claude Documentation](https://claude.ai/docs)
- [MemoryTrust Python SDK](../python-sdk/)
