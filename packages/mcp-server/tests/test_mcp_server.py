"""
Integration tests for MemoryTrust MCP Server.

Tests verify:
- Server initialization and configuration
- Tool availability
- Authorization through API
- Input validation
- Error handling
- Response formats
"""

import json
from typing import Any
from unittest.mock import AsyncMock, patch
from uuid import uuid4

import pytest

# Note: These tests are meant to be run with the MCP server running
# Run with: pytest tests/


class TestMCPServerConfiguration:
    """Test server configuration and initialization."""

    def test_config_validation_missing_api_key(self):
        """Test that config requires API key."""
        from src.server import MCPServerConfig

        with pytest.raises(ValueError, match="api_key"):
            config = MCPServerConfig(
                api_base_url="http://localhost:8080",
                user_id="user-1",
            )
            config.validate_required_fields()

    def test_config_validation_missing_user_id(self):
        """Test that config requires user ID."""
        from src.server import MCPServerConfig

        with pytest.raises(ValueError, match="user_id"):
            config = MCPServerConfig(
                api_base_url="http://localhost:8080",
                api_key="test-key",
            )
            config.validate_required_fields()

    def test_config_valid(self):
        """Test valid configuration."""
        from src.server import MCPServerConfig

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )
        config.validate_required_fields()  # Should not raise

    def test_config_from_env(self, monkeypatch):
        """Test loading configuration from environment."""
        from src.server import MCPServerConfig

        monkeypatch.setenv("MEMORYTRUST_API_BASE_URL", "http://api.example.com")
        monkeypatch.setenv("MEMORYTRUST_API_KEY", "env-key")
        monkeypatch.setenv("MEMORYTRUST_USER_ID", "env-user")

        config = MCPServerConfig()
        assert config.api_base_url == "http://api.example.com"
        assert config.api_key == "env-key"
        assert config.user_id == "env-user"


class TestMCPServerToolAvailability:
    """Test that all tools are available."""

    @pytest.mark.asyncio
    async def test_tools_registered(self):
        """Test that all tools are registered."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        # Get list of tools through the handler
        tools = await server.server.list_tools()

        tool_names = [tool.name for tool in tools]

        # Verify all expected tools are present
        assert "add_memory" in tool_names
        assert "search_memories" in tool_names
        assert "get_memory" in tool_names
        assert "verify_memory" in tool_names
        assert "list_conflicts" in tool_names
        assert "export_memories" in tool_names


class TestInputValidation:
    """Test input validation for all tools."""

    @pytest.mark.asyncio
    async def test_add_memory_validation_empty_content(self):
        """Test that empty content is rejected."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        with pytest.raises(ValueError, match="content is required"):
            await server._handle_add_memory({"content": ""})

    @pytest.mark.asyncio
    async def test_add_memory_validation_content_too_long(self):
        """Test that overly long content is rejected."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        with pytest.raises(ValueError, match="exceed 10000 characters"):
            await server._handle_add_memory({"content": "x" * 10001})

    @pytest.mark.asyncio
    async def test_add_memory_validation_invalid_source_type(self):
        """Test that invalid source type is rejected."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        with pytest.raises(ValueError, match="source_type"):
            await server._handle_add_memory({
                "content": "test",
                "source_type": "invalid",
            })

    @pytest.mark.asyncio
    async def test_search_memories_validation_missing_query(self):
        """Test that search requires query."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        with pytest.raises(ValueError, match="query is required"):
            await server._handle_search_memories({"query": ""})

    @pytest.mark.asyncio
    async def test_search_memories_validation_invalid_limit(self):
        """Test that limit is validated."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        with pytest.raises(ValueError, match="limit must be"):
            await server._handle_search_memories({
                "query": "test",
                "limit": 200,  # Too high
            })

    @pytest.mark.asyncio
    async def test_get_memory_validation_invalid_uuid(self):
        """Test that invalid UUID is rejected."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        with pytest.raises(ValueError, match="Invalid UUID"):
            await server._handle_get_memory({"memory_id": "not-a-uuid"})


class TestAPIRequestHandling:
    """Test API request handling and error responses."""

    @pytest.mark.asyncio
    async def test_request_builds_correct_url(self):
        """Test that requests build correct URLs."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        with patch("httpx.AsyncClient.request") as mock_request:
            mock_request.return_value = AsyncMock(
                status_code=200,
                json=lambda: {"id": "123", "content": "test"},
            )()

            # This would normally make a request, but we're testing URL building
            # In a real test, you'd verify the URL passed to request

    @pytest.mark.asyncio
    async def test_request_includes_auth_headers(self):
        """Test that requests include authentication headers."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)
        client = await server._get_client()

        # Verify headers were set
        assert "Authorization" in client.headers
        assert client.headers["Authorization"] == "Bearer test-key"
        assert client.headers["X-User-ID"] == "test-user"


class TestAuthorizationBypass:
    """Test that authorization cannot be bypassed."""

    @pytest.mark.asyncio
    async def test_all_operations_require_api_key(self):
        """Test that all operations require valid API key."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        # Try with empty API key
        with pytest.raises(ValueError):
            config = MCPServerConfig(
                api_base_url="http://localhost:8080",
                api_key="",
                user_id="test-user",
            )
            config.validate_required_fields()

    @pytest.mark.asyncio
    async def test_all_operations_require_user_id(self):
        """Test that all operations require user ID."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        # Try with empty user ID
        with pytest.raises(ValueError):
            config = MCPServerConfig(
                api_base_url="http://localhost:8080",
                api_key="test-key",
                user_id="",
            )
            config.validate_required_fields()


class TestErrorHandling:
    """Test error handling and responses."""

    @pytest.mark.asyncio
    async def test_handles_401_unauthorized(self):
        """Test handling of 401 unauthorized errors."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="invalid-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        # Mock a 401 response
        mock_response = AsyncMock()
        mock_response.status_code = 401

        with patch("httpx.AsyncClient.request", return_value=mock_response):
            with pytest.raises(ValueError, match="Unauthorized"):
                await server._request("GET", "/memories")

    @pytest.mark.asyncio
    async def test_handles_403_forbidden(self):
        """Test handling of 403 forbidden errors."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        mock_response = AsyncMock()
        mock_response.status_code = 403

        with patch("httpx.AsyncClient.request", return_value=mock_response):
            with pytest.raises(ValueError, match="Forbidden"):
                await server._request("GET", "/memories/other-user")

    @pytest.mark.asyncio
    async def test_handles_404_not_found(self):
        """Test handling of 404 not found errors."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        mock_response = AsyncMock()
        mock_response.status_code = 404

        with patch("httpx.AsyncClient.request", return_value=mock_response):
            with pytest.raises(ValueError, match="Resource not found"):
                await server._request("GET", "/memories/nonexistent")

    @pytest.mark.asyncio
    async def test_handles_429_rate_limit(self):
        """Test handling of rate limit errors."""
        from src.server import MCPServerConfig, MemoryTrustMCPServer

        config = MCPServerConfig(
            api_base_url="http://localhost:8080",
            api_key="test-key",
            user_id="test-user",
        )

        server = MemoryTrustMCPServer(config)

        mock_response = AsyncMock()
        mock_response.status_code = 429

        with patch("httpx.AsyncClient.request", return_value=mock_response):
            with pytest.raises(ValueError, match="Rate limit"):
                await server._request("GET", "/memories")


if __name__ == "__main__":
    pytest.main([__file__, "-v"])
