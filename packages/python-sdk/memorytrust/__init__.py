"""
MemoryTrust Python SDK

Provides a client library for interacting with the MemoryTrust API,
enabling trusted memory management, verification, and conflict resolution.
"""

from memorytrust.client import MemoryTrust, AsyncMemoryTrust
from memorytrust.models import (
    Memory,
    MemoryTrustAssessment,
    ConflictReport,
    RepairRequest,
    MemoryHistory,
    VerificationResult,
    AuthResponse,
    ConflictResolution,
    SearchQuery,
    SearchResponse,
)
from memorytrust.exceptions import (
    MemoryTrustError,
    APIError,
    ValidationError,
    NotFoundError,
    ConflictError,
    RateLimitError,
    TimeoutError,
)

__version__ = "1.0.0"
__author__ = "MemoryTrust Team"
__email__ = "team@memorytrust.io"

__all__ = [
    "MemoryTrust",
    "AsyncMemoryTrust",
    "Memory",
    "MemoryTrustAssessment",
    "ConflictReport",
    "RepairRequest",
    "MemoryHistory",
    "VerificationResult",
    "AuthResponse",
    "ConflictResolution",
    "SearchQuery",
    "SearchResponse",
    "MemoryTrustError",
    "APIError",
    "ValidationError",
    "NotFoundError",
    "ConflictError",
    "RateLimitError",
    "TimeoutError",
]
