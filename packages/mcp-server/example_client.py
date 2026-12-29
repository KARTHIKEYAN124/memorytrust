#!/usr/bin/env python
"""
Example MCP client for MemoryTrust.

Demonstrates how to:
1. Connect to the MemoryTrust MCP server
2. Use available tools
3. Handle responses and errors
4. Manage the connection lifecycle
"""

import asyncio
import json
import os
import sys
from typing import Any, Optional

try:
    from mcp.client.stdio import StdioMCPClient
except ImportError:
    print("Error: mcp package not installed. Install with: pip install mcp")
    sys.exit(1)


class MemoryTrustMCPClient:
    """Example client for MemoryTrust MCP server."""

    def __init__(
        self,
        api_base_url: str = "http://localhost:8080",
        api_key: str = "",
        user_id: str = "",
        agent_id: str = "example-client",
        mcp_server_command: str = "python",
        mcp_server_args: Optional[list[str]] = None,
    ):
        """
        Initialize the MCP client.

        Args:
            api_base_url: Base URL of MemoryTrust API
            api_key: API key for authentication
            user_id: User ID
            agent_id: Agent ID for operations
            mcp_server_command: Command to run MCP server
            mcp_server_args: Arguments for MCP server command
        """
        self.api_base_url = api_base_url
        self.api_key = api_key
        self.user_id = user_id
        self.agent_id = agent_id
        self.mcp_server_command = mcp_server_command

        if mcp_server_args is None:
            mcp_server_args = ["src/server.py"]
        self.mcp_server_args = mcp_server_args

        self.client: Optional[StdioMCPClient] = None

    async def connect(self) -> None:
        """Connect to the MCP server."""
        print("Connecting to MemoryTrust MCP server...")

        env = {
            "MEMORYTRUST_API_BASE_URL": self.api_base_url,
            "MEMORYTRUST_API_KEY": self.api_key,
            "MEMORYTRUST_USER_ID": self.user_id,
            "MEMORYTRUST_AGENT_ID": self.agent_id,
        }

        self.client = StdioMCPClient(
            command=self.mcp_server_command,
            args=self.mcp_server_args,
            env=env,
        )

        await self.client.aconnect()
        print("Connected successfully!")

    async def disconnect(self) -> None:
        """Disconnect from the MCP server."""
        if self.client:
            await self.client.adisconnect()
            print("Disconnected.")

    async def list_tools(self) -> list[dict[str, Any]]:
        """List available tools."""
        if not self.client:
            raise RuntimeError("Not connected to MCP server")

        tools = await self.client.list_tools()
        return [t.model_dump() for t in tools]

    async def call_tool(
        self, tool_name: str, arguments: dict[str, Any]
    ) -> dict[str, Any]:
        """
        Call a tool.

        Args:
            tool_name: Name of the tool
            arguments: Tool arguments

        Returns:
            Tool result
        """
        if not self.client:
            raise RuntimeError("Not connected to MCP server")

        result = await self.client.call_tool(tool_name, arguments)

        # Parse the result
        if result.content:
            content = result.content[0]
            if hasattr(content, "text"):
                try:
                    return json.loads(content.text)
                except json.JSONDecodeError:
                    return {"raw": content.text}
        return {"error": "Empty response"}

    async def add_memory(
        self,
        content: str,
        tags: Optional[list[str]] = None,
        source_type: str = "agent",
        metadata: Optional[dict[str, Any]] = None,
    ) -> dict[str, Any]:
        """
        Add a memory.

        Args:
            content: Memory content
            tags: Optional tags
            source_type: Type of source
            metadata: Optional metadata

        Returns:
            Tool result
        """
        arguments = {
            "content": content,
            "source_type": source_type,
        }

        if tags:
            arguments["tags"] = tags
        if metadata:
            arguments["metadata"] = metadata

        return await self.call_tool("add_memory", arguments)

    async def search_memories(
        self,
        query: str,
        tags: Optional[list[str]] = None,
        limit: int = 10,
        status: Optional[str] = None,
    ) -> dict[str, Any]:
        """
        Search memories.

        Args:
            query: Search query
            tags: Optional tag filter
            limit: Results limit
            status: Optional status filter

        Returns:
            Tool result
        """
        arguments = {
            "query": query,
            "limit": limit,
        }

        if tags:
            arguments["tags"] = tags
        if status:
            arguments["status"] = status

        return await self.call_tool("search_memories", arguments)

    async def get_memory(self, memory_id: str) -> dict[str, Any]:
        """
        Get a specific memory.

        Args:
            memory_id: Memory UUID

        Returns:
            Tool result
        """
        return await self.call_tool("get_memory", {"memory_id": memory_id})

    async def verify_memory(
        self, memory_id: str, method: Optional[str] = None
    ) -> dict[str, Any]:
        """
        Verify a memory.

        Args:
            memory_id: Memory UUID
            method: Optional verification method

        Returns:
            Tool result
        """
        arguments = {"memory_id": memory_id}
        if method:
            arguments["method"] = method

        return await self.call_tool("verify_memory", arguments)

    async def list_conflicts(
        self, limit: int = 20, offset: int = 0
    ) -> dict[str, Any]:
        """
        List conflicts.

        Args:
            limit: Results limit
            offset: Pagination offset

        Returns:
            Tool result
        """
        return await self.call_tool(
            "list_conflicts",
            {"limit": limit, "offset": offset},
        )

    async def export_memories(
        self,
        export_format: str = "json",
        include_history: bool = True,
        tags: Optional[list[str]] = None,
    ) -> dict[str, Any]:
        """
        Export memories.

        Args:
            export_format: Format (json or csv)
            include_history: Include history
            tags: Optional tag filter

        Returns:
            Tool result
        """
        arguments = {
            "format": export_format,
            "include_history": include_history,
        }

        if tags:
            arguments["tags"] = tags

        return await self.call_tool("export_memories", arguments)


async def main() -> None:
    """Run example demonstrations."""
    # Load configuration from environment
    api_base_url = os.getenv(
        "MEMORYTRUST_API_BASE_URL", "http://localhost:8080"
    )
    api_key = os.getenv("MEMORYTRUST_API_KEY", "demo-key-12345")
    user_id = os.getenv("MEMORYTRUST_USER_ID", "demo-user")
    agent_id = os.getenv("MEMORYTRUST_AGENT_ID", "example-client")

    # Create client
    client = MemoryTrustMCPClient(
        api_base_url=api_base_url,
        api_key=api_key,
        user_id=user_id,
        agent_id=agent_id,
        mcp_server_args=["packages/mcp-server/src/server.py"],
    )

    try:
        # Connect to server
        await client.connect()

        # List available tools
        print("\n=== Available Tools ===")
        tools = await client.list_tools()
        for tool in tools:
            print(f"- {tool['name']}: {tool.get('description', 'N/A')}")

        # Example 1: Add a memory
        print("\n=== Example 1: Adding a Memory ===")
        try:
            result = await client.add_memory(
                content="Claude prefers clear, concise explanations with examples",
                tags=["preferences", "communication-style"],
                source_type="agent",
                metadata={"conversation_id": "conv-123"},
            )
            print(f"Result: {json.dumps(result, indent=2)}")

            if "memory_id" in result:
                memory_id = result["memory_id"]

                # Example 2: Retrieve the memory
                print("\n=== Example 2: Retrieving a Memory ===")
                result = await client.get_memory(memory_id)
                print(f"Result: {json.dumps(result, indent=2)}")

                # Example 3: Verify the memory
                print("\n=== Example 3: Verifying a Memory ===")
                result = await client.verify_memory(
                    memory_id, method="CHECKSUM"
                )
                print(f"Result: {json.dumps(result, indent=2)}")

        except Exception as e:
            print(f"Error: {e}")

        # Example 4: Search memories
        print("\n=== Example 4: Searching Memories ===")
        try:
            result = await client.search_memories(
                query="preferences",
                tags=["preferences"],
                limit=5,
            )
            print(f"Result: {json.dumps(result, indent=2)}")
        except Exception as e:
            print(f"Error: {e}")

        # Example 5: List conflicts
        print("\n=== Example 5: Listing Conflicts ===")
        try:
            result = await client.list_conflicts(limit=10)
            print(f"Result: {json.dumps(result, indent=2)}")
        except Exception as e:
            print(f"Error: {e}")

        # Example 6: Export memories
        print("\n=== Example 6: Exporting Memories ===")
        try:
            result = await client.export_memories(
                export_format="json",
                include_history=True,
            )
            print(f"Result: {json.dumps(result, indent=2)}")
        except Exception as e:
            print(f"Error: {e}")

    finally:
        await client.disconnect()


if __name__ == "__main__":
    asyncio.run(main())
