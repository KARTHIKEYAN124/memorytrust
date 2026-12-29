"""
MemoryTrust MCP Server package.

Provides Model Context Protocol (MCP) server for secure AI memory operations.
"""

__version__ = "0.1.0"
__author__ = "MemoryTrust Team"
__email__ = "team@memorytrust.dev"

from src.server import MCPServerConfig, MemoryTrustMCPServer

__all__ = [
    "MCPServerConfig",
    "MemoryTrustMCPServer",
]
