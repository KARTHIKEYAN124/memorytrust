"""
MemoryTrust MCP (Model Context Protocol) Server

This server exposes MemoryTrust memory operations through the MCP protocol,
ensuring all operations go through the same authorization layer as the API.
No agents can bypass memory governance controls.
"""

import asyncio
import json
import logging
import os
import sys
from datetime import datetime, timedelta
from typing import Any, Optional
from uuid import UUID

import httpx
import structlog
from mcp.server import Server
from mcp.server.stdio import stdio_server
from mcp.types import TextContent, Tool
from pydantic import BaseModel, Field, ValidationError as PydanticValidationError

# Configure structured logging
structlog.configure(
    processors=[
        structlog.stdlib.ProcessorFormatter.wrap_for_formatter,
    ],
    context_class=dict,
    logger_factory=structlog.stdlib.LoggerFactory(),
    cache_logger_on_first_use=True,
)

logger = structlog.get_logger(__name__)


class MCPServerConfig(BaseModel):
    """Configuration for the MCP server."""

    api_base_url: str = Field(
        default_factory=lambda: os.getenv("MEMORYTRUST_API_BASE_URL", "http://localhost:8080"),
        description="Base URL of the MemoryTrust API",
    )
    api_key: str = Field(
        default_factory=lambda: os.getenv("MEMORYTRUST_API_KEY", ""),
        description="API key for MemoryTrust authentication",
    )
    user_id: str = Field(
        default_factory=lambda: os.getenv("MEMORYTRUST_USER_ID", ""),
        description="User ID making the MCP requests",
    )
    agent_id: str = Field(
        default_factory=lambda: os.getenv("MEMORYTRUST_AGENT_ID", "agent-001"),
        description="Agent ID for memory operations",
    )
    timeout: float = Field(
        default=30.0,
        description="HTTP request timeout in seconds",
    )
    max_retries: int = Field(
        default=3,
        description="Maximum number of retries for failed requests",
    )

    def validate_required_fields(self) -> None:
        """Validate that required fields are set."""
        if not self.api_base_url:
            raise ValueError("api_base_url is required (MEMORYTRUST_API_BASE_URL)")
        if not self.api_key:
            raise ValueError("api_key is required (MEMORYTRUST_API_KEY)")
        if not self.user_id:
            raise ValueError("user_id is required (MEMORYTRUST_USER_ID)")


class MemoryTrustMCPServer:
    """
    MCP server for MemoryTrust memory operations.

    Provides tools for:
    - add_memory: Create new memories with provenance
    - search_memories: Search for memories by query
    - get_memory: Retrieve a specific memory
    - verify_memory: Verify memory integrity
    - list_conflicts: List conflicted memories
    - export_memories: Export memories with audit trail

    All operations are authorized through the MemoryTrust API.
    """

    def __init__(self, config: MCPServerConfig) -> None:
        """
        Initialize the MCP server.

        Args:
            config: Server configuration

        Raises:
            ValueError: If required configuration is missing
        """
        config.validate_required_fields()
        self.config = config
        self.server = Server("memorytrust-mcp-server")
        self._client: Optional[httpx.AsyncClient] = None
        self._setup_tools()

    async def _list_tools(self) -> list[Tool]:
        """Return the registered tool definitions."""
        return await self._list_tools_handler()

    def _setup_tools(self) -> None:
        """Register MCP tools."""
        @self.server.call_tool()
        async def handle_tool_call(name: str, arguments: dict[str, Any]) -> list[TextContent]:
            """Handle tool calls from MCP clients."""
            await logger.ainfo(
                "tool_called",
                tool_name=name,
                has_arguments=bool(arguments),
            )

            try:
                if name == "add_memory":
                    result = await self._handle_add_memory(arguments)
                elif name == "search_memories":
                    result = await self._handle_search_memories(arguments)
                elif name == "get_memory":
                    result = await self._handle_get_memory(arguments)
                elif name == "verify_memory":
                    result = await self._handle_verify_memory(arguments)
                elif name == "list_conflicts":
                    result = await self._handle_list_conflicts(arguments)
                elif name == "export_memories":
                    result = await self._handle_export_memories(arguments)
                else:
                    result = {"error": f"Unknown tool: {name}"}

                return [TextContent(type="text", text=json.dumps(result, default=str))]

            except Exception as e:
                await logger.aerror(
                    "tool_error",
                    tool_name=name,
                    error=str(e),
                    exc_info=True,
                )
                return [
                    TextContent(
                        type="text",
                        text=json.dumps(
                            {"error": str(e), "type": type(e).__name__},
                            default=str,
                        ),
                    )
                ]

        # List available tools
        async def handle_list_tools() -> list[Tool]:
            """List available MCP tools."""
            return [
                Tool(
                    name="add_memory",
                    description="Add a new memory to MemoryTrust with provenance tracking",
                    inputSchema={
                        "type": "object",
                        "properties": {
                            "content": {
                                "type": "string",
                                "description": "The memory content to store",
                            },
                            "tags": {
                                "type": "array",
                                "items": {"type": "string"},
                                "description": "Tags for categorization (optional)",
                            },
                            "source_type": {
                                "type": "string",
                                "description": "Type of source (agent, user, sensor, etc.)",
                                "default": "agent",
                            },
                            "metadata": {
                                "type": "object",
                                "description": "Additional metadata (optional)",
                            },
                        },
                        "required": ["content"],
                    },
                ),
                Tool(
                    name="search_memories",
                    description="Search for memories matching a query",
                    inputSchema={
                        "type": "object",
                        "properties": {
                            "query": {
                                "type": "string",
                                "description": "Search query",
                            },
                            "tags": {
                                "type": "array",
                                "items": {"type": "string"},
                                "description": "Filter by tags (optional)",
                            },
                            "limit": {
                                "type": "integer",
                                "description": "Maximum results to return",
                                "default": 10,
                            },
                            "offset": {
                                "type": "integer",
                                "description": "Pagination offset",
                                "default": 0,
                            },
                            "status": {
                                "type": "string",
                                "description": "Filter by status (optional)",
                            },
                        },
                        "required": ["query"],
                    },
                ),
                Tool(
                    name="get_memory",
                    description="Retrieve a specific memory by ID",
                    inputSchema={
                        "type": "object",
                        "properties": {
                            "memory_id": {
                                "type": "string",
                                "description": "UUID of the memory to retrieve",
                            },
                        },
                        "required": ["memory_id"],
                    },
                ),
                Tool(
                    name="verify_memory",
                    description="Verify the integrity and validity of a memory",
                    inputSchema={
                        "type": "object",
                        "properties": {
                            "memory_id": {
                                "type": "string",
                                "description": "UUID of the memory to verify",
                            },
                            "method": {
                                "type": "string",
                                "description": "Verification method (optional)",
                            },
                        },
                        "required": ["memory_id"],
                    },
                ),
                Tool(
                    name="list_conflicts",
                    description="List conflicted memories for the current user",
                    inputSchema={
                        "type": "object",
                        "properties": {
                            "limit": {
                                "type": "integer",
                                "description": "Maximum results to return",
                                "default": 20,
                            },
                            "offset": {
                                "type": "integer",
                                "description": "Pagination offset",
                                "default": 0,
                            },
                        },
                    },
                ),
                Tool(
                    name="export_memories",
                    description="Export memories with audit trail for compliance",
                    inputSchema={
                        "type": "object",
                        "properties": {
                            "format": {
                                "type": "string",
                                "description": "Export format (json or csv)",
                                "default": "json",
                            },
                            "include_history": {
                                "type": "boolean",
                                "description": "Include modification history",
                                "default": True,
                            },
                            "tags": {
                                "type": "array",
                                "items": {"type": "string"},
                                "description": "Export only memories with these tags (optional)",
                            },
                        },
                    },
                ),
            ]

        self._list_tools_handler = handle_list_tools
        self.server.list_tools()(handle_list_tools)
        self.server.list_tools = self._list_tools


    async def _get_client(self) -> httpx.AsyncClient:
        """Get or create HTTP client."""
        if self._client is None:
            self._client = httpx.AsyncClient(
                timeout=self.config.timeout,
                headers={
                    "Authorization": f"Bearer {self.config.api_key}",
                    "User-Agent": "memorytrust-mcp-server/0.1.0",
                    "X-User-ID": self.config.user_id,
                    "X-Agent-ID": self.config.agent_id,
                },
            )
        return self._client

    async def _request(
        self,
        method: str,
        endpoint: str,
        data: Optional[dict[str, Any]] = None,
        params: Optional[dict[str, Any]] = None,
    ) -> dict[str, Any]:
        """
        Make an HTTP request to the MemoryTrust API.

        Args:
            method: HTTP method (GET, POST, etc.)
            endpoint: API endpoint path
            data: JSON body data
            params: Query parameters

        Returns:
            Parsed JSON response

        Raises:
            ValueError: If the request fails
        """
        client = await self._get_client()
        url = f"{self.config.api_base_url.rstrip('/')}/api/v1{endpoint}"

        try:
            response = await client.request(method, url, json=data, params=params)

            if response.status_code == 429:
                raise ValueError("Rate limit exceeded")

            if response.status_code == 404:
                raise ValueError("Resource not found")

            if response.status_code == 401:
                raise ValueError("Unauthorized - check API key")

            if response.status_code == 403:
                raise ValueError("Forbidden - insufficient permissions")

            if response.status_code >= 400:
                raise ValueError(f"API error ({response.status_code}): {response.text}")

            return response.json()

        except httpx.RequestError as e:
            raise ValueError(f"Request failed: {str(e)}")

    def _validate_uuid(self, value: str) -> str:
        """Validate UUID format."""
        try:
            UUID(value)
            return value
        except (ValueError, AttributeError):
            raise ValueError(f"Invalid UUID format: {value}")

    async def _handle_add_memory(self, arguments: dict[str, Any]) -> dict[str, Any]:
        """
        Handle add_memory tool call.

        Args:
            arguments: Tool arguments

        Returns:
            Tool result
        """
        # Validate required arguments
        content = arguments.get("content", "").strip()
        if not content:
            raise ValueError("content is required and must not be empty")

        if len(content) > 10000:
            raise ValueError("content must not exceed 10000 characters")

        # Extract optional arguments
        tags = arguments.get("tags", [])
        if not isinstance(tags, list):
            raise ValueError("tags must be an array")

        source_type = arguments.get("source_type", "agent")
        if source_type not in ("agent", "user", "sensor", "system"):
            raise ValueError("source_type must be one of: agent, user, sensor, system")

        metadata = arguments.get("metadata", {})
        if not isinstance(metadata, dict):
            raise ValueError("metadata must be an object")

        # Prepare request
        data = {
            "agent_id": self.config.agent_id,
            "content": content,
            "tags": tags,
            "provenance": {
                "source_type": source_type,
                "source_id": f"mcp-{self.config.agent_id}",
                "captured_by": self.config.agent_id,
                "metadata": metadata,
            },
        }

        await logger.ainfo(
            "add_memory_called",
            content_length=len(content),
            tags_count=len(tags),
        )

        result = await self._request("POST", "/memories", data=data)

        await logger.ainfo(
            "memory_added",
            memory_id=result.get("id"),
            status=result.get("status"),
        )

        return {
            "success": True,
            "memory_id": result.get("id"),
            "status": result.get("status"),
            "created_at": result.get("created_at"),
        }

    async def _handle_search_memories(self, arguments: dict[str, Any]) -> dict[str, Any]:
        """
        Handle search_memories tool call.

        Args:
            arguments: Tool arguments

        Returns:
            Tool result
        """
        query = arguments.get("query", "").strip()
        if not query:
            raise ValueError("query is required")

        if len(query) > 1000:
            raise ValueError("query must not exceed 1000 characters")

        # Validate pagination
        limit = arguments.get("limit", 10)
        if not isinstance(limit, int) or limit < 1 or limit > 100:
            raise ValueError("limit must be an integer between 1 and 100")

        offset = arguments.get("offset", 0)
        if not isinstance(offset, int) or offset < 0:
            raise ValueError("offset must be a non-negative integer")

        # Build query parameters
        params = {
            "query": query,
            "limit": limit,
            "offset": offset,
        }

        tags = arguments.get("tags", [])
        if tags:
            if not isinstance(tags, list):
                raise ValueError("tags must be an array")
            params["tags"] = ",".join(tags)

        status = arguments.get("status")
        if status:
            if status not in (
                "CANDIDATE",
                "VALIDATING",
                "REJECTED",
                "ACTIVE",
                "CONTESTED",
                "SUPERSEDED",
                "EXPIRED",
                "REPAIR_PENDING",
                "DELETION_PENDING",
                "DELETED",
            ):
                raise ValueError("Invalid memory status")
            params["status"] = status

        await logger.ainfo(
            "search_memories_called",
            query=query,
            limit=limit,
            offset=offset,
        )

        result = await self._request("GET", "/memories/search", params=params)

        await logger.ainfo(
            "search_complete",
            total_hits=result.get("total"),
            returned=len(result.get("memories", [])),
        )

        return {
            "success": True,
            "total": result.get("total"),
            "memories": result.get("memories", []),
            "query": query,
        }

    async def _handle_get_memory(self, arguments: dict[str, Any]) -> dict[str, Any]:
        """
        Handle get_memory tool call.

        Args:
            arguments: Tool arguments

        Returns:
            Tool result
        """
        memory_id = arguments.get("memory_id", "").strip()
        if not memory_id:
            raise ValueError("memory_id is required")

        memory_id = self._validate_uuid(memory_id)

        await logger.ainfo("get_memory_called", memory_id=memory_id)

        result = await self._request("GET", f"/memories/{memory_id}")

        await logger.ainfo(
            "memory_retrieved",
            memory_id=memory_id,
            status=result.get("status"),
        )

        return {
            "success": True,
            "memory": result,
        }

    async def _handle_verify_memory(self, arguments: dict[str, Any]) -> dict[str, Any]:
        """
        Handle verify_memory tool call.

        Args:
            arguments: Tool arguments

        Returns:
            Tool result
        """
        memory_id = arguments.get("memory_id", "").strip()
        if not memory_id:
            raise ValueError("memory_id is required")

        memory_id = self._validate_uuid(memory_id)

        method = arguments.get("method")
        if method and method not in (
            "CHECKSUM",
            "CRYPTOGRAPHIC",
            "WITNESS",
            "SOURCE_VALIDATION",
            "TEMPORAL_CONSISTENCY",
            "PATTERN_ANALYSIS",
        ):
            raise ValueError("Invalid verification method")

        data = {}
        if method:
            data["method"] = method

        await logger.ainfo(
            "verify_memory_called",
            memory_id=memory_id,
            method=method,
        )

        result = await self._request("POST", f"/memories/{memory_id}/verify", data=data)

        await logger.ainfo(
            "memory_verified",
            memory_id=memory_id,
            is_valid=result.get("is_valid"),
            trust_score=result.get("trust_score"),
        )

        return {
            "success": True,
            "is_valid": result.get("is_valid"),
            "trust_score": result.get("trust_score"),
            "trust_level": result.get("trust_level"),
            "verification_notes": result.get("notes"),
        }

    async def _handle_list_conflicts(self, arguments: dict[str, Any]) -> dict[str, Any]:
        """
        Handle list_conflicts tool call.

        Args:
            arguments: Tool arguments

        Returns:
            Tool result
        """
        # Validate pagination
        limit = arguments.get("limit", 20)
        if not isinstance(limit, int) or limit < 1 or limit > 100:
            raise ValueError("limit must be an integer between 1 and 100")

        offset = arguments.get("offset", 0)
        if not isinstance(offset, int) or offset < 0:
            raise ValueError("offset must be a non-negative integer")

        params = {
            "limit": limit,
            "offset": offset,
        }

        await logger.ainfo(
            "list_conflicts_called",
            limit=limit,
            offset=offset,
        )

        result = await self._request("GET", "/memories/conflicts", params=params)

        await logger.ainfo(
            "conflicts_listed",
            total_conflicts=result.get("total"),
            returned=len(result.get("conflicts", [])),
        )

        return {
            "success": True,
            "total": result.get("total"),
            "conflicts": result.get("conflicts", []),
        }

    async def _handle_export_memories(self, arguments: dict[str, Any]) -> dict[str, Any]:
        """
        Handle export_memories tool call.

        Args:
            arguments: Tool arguments

        Returns:
            Tool result
        """
        export_format = arguments.get("format", "json")
        if export_format not in ("json", "csv"):
            raise ValueError("format must be either 'json' or 'csv'")

        include_history = arguments.get("include_history", True)
        if not isinstance(include_history, bool):
            raise ValueError("include_history must be a boolean")

        tags = arguments.get("tags", [])
        if not isinstance(tags, list):
            raise ValueError("tags must be an array")

        params = {
            "format": export_format,
            "include_history": include_history,
        }

        if tags:
            params["tags"] = ",".join(tags)

        await logger.ainfo(
            "export_memories_called",
            format=export_format,
            include_history=include_history,
            tags_count=len(tags),
        )

        result = await self._request("POST", "/memories/export", params=params)

        await logger.ainfo(
            "memories_exported",
            export_id=result.get("export_id"),
            format=export_format,
        )

        return {
            "success": True,
            "export_id": result.get("export_id"),
            "format": export_format,
            "created_at": result.get("created_at"),
            "download_url": result.get("download_url"),
        }

    async def run(self) -> None:
        """
        Run the MCP server using stdio transport.

        This method starts the server and maintains the connection
        until the process exits.
        """
        try:
            await logger.ainfo("mcp_server_starting", config_summary="MCP server initialized")
            async with stdio_server() as (read_stream, write_stream):
                await logger.ainfo("mcp_session_started")
                await self.server.run(
                    read_stream,
                    write_stream,
                    self.server.create_initialization_options(),
                )
        except Exception as e:
            await logger.aerror("mcp_server_error", error=str(e), exc_info=True)
            raise
        finally:
            if self._client:
                await self._client.aclose()
            await logger.ainfo("mcp_server_stopped")

    async def close(self) -> None:
        """Clean up resources."""
        if self._client:
            await self._client.aclose()


async def main() -> None:
    """Main entry point for the MCP server."""
    # Load configuration from environment
    try:
        config = MCPServerConfig()
    except (PydanticValidationError, ValueError) as e:
        logger.error(f"Configuration error: {str(e)}")
        sys.exit(1)

    # Create and run server
    mcp_server = MemoryTrustMCPServer(config)

    try:
        await mcp_server.run()
    except KeyboardInterrupt:
        await logger.ainfo("server_interrupted")
    except Exception as e:
        await logger.aerror("server_error", error=str(e), exc_info=True)
        sys.exit(1)
    finally:
        await mcp_server.close()


if __name__ == "__main__":
    asyncio.run(main())
