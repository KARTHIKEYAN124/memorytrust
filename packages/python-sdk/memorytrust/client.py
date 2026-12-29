"""
MemoryTrust SDK client for interacting with the MemoryTrust API.
"""

import asyncio
import logging
from datetime import datetime, timedelta
from typing import Any, Optional
from uuid import UUID

import httpx
from tenacity import (
    AsyncRetrying,
    Retrying,
    retry_if_exception_type,
    stop_after_attempt,
    wait_exponential,
)

from memorytrust.exceptions import (
    APIError,
    ConflictError,
    MemoryTrustError,
    NotFoundError,
    RateLimitError,
    TimeoutError,
    ValidationError,
)
from memorytrust.models import (
    ConflictReport,
    Memory,
    MemoryHistory,
    MemoryTrustAssessment,
    RepairRequest,
    SearchQuery,
    SearchResponse,
    VerificationResult,
)

logger = logging.getLogger(__name__)


class RateLimiter:
    """Simple rate limiter for API requests."""

    def __init__(self, calls_per_minute: int = 60):
        """
        Initialize the rate limiter.

        Args:
            calls_per_minute: Number of calls allowed per minute.
        """
        self.calls_per_minute = calls_per_minute
        self.min_interval = 60.0 / calls_per_minute
        self.last_call_time = 0.0

    def wait_if_needed(self) -> None:
        """Block if necessary to maintain rate limit."""
        import time

        elapsed = time.time() - self.last_call_time
        if elapsed < self.min_interval:
            time.sleep(self.min_interval - elapsed)
        self.last_call_time = time.time()

    async def wait_if_needed_async(self) -> None:
        """Asynchronously block if necessary to maintain rate limit."""
        import time

        elapsed = time.time() - self.last_call_time
        if elapsed < self.min_interval:
            await asyncio.sleep(self.min_interval - elapsed)
        self.last_call_time = time.time()


class MemoryTrust:
    """
    Synchronous client for the MemoryTrust API.

    Provides methods for managing memories, verification, conflict resolution,
    and repair operations in the MemoryTrust system.
    """

    def __init__(
        self,
        api_base_url: str,
        api_key: str,
        timeout: float = 30.0,
        max_retries: int = 3,
        calls_per_minute: int = 60,
    ):
        """
        Initialize the MemoryTrust client.

        Args:
            api_base_url: Base URL of the MemoryTrust API.
            api_key: API key for authentication.
            timeout: Request timeout in seconds.
            max_retries: Maximum number of retries for failed requests.
            calls_per_minute: Rate limit for API calls.

        Raises:
            ValidationError: If parameters are invalid.
        """
        if not api_base_url:
            raise ValidationError("api_base_url is required", field="api_base_url")
        if not api_key:
            raise ValidationError("api_key is required", field="api_key")

        self.api_base_url = api_base_url.rstrip("/")
        self.api_key = api_key
        self.timeout = timeout
        self.max_retries = max_retries
        self._rate_limiter = RateLimiter(calls_per_minute)
        self._client = httpx.Client(
            timeout=timeout,
            headers={"Authorization": f"Bearer {api_key}", "User-Agent": "memorytrust-python-sdk/1.0"},
        )

    def close(self) -> None:
        """Close the HTTP client."""
        self._client.close()

    def __enter__(self) -> "MemoryTrust":
        """Context manager entry."""
        return self

    def __exit__(self, exc_type: Any, exc_val: Any, exc_tb: Any) -> None:
        """Context manager exit."""
        self.close()

    def _build_url(self, endpoint: str) -> str:
        """Build full URL from endpoint."""
        return f"{self.api_base_url}/api/v1{endpoint}"

    def _handle_response(self, response: httpx.Response) -> dict[str, Any]:
        """
        Handle HTTP response and raise appropriate exceptions.

        Args:
            response: The HTTP response.

        Returns:
            Parsed JSON response.

        Raises:
            Various MemoryTrustError subclasses based on status code.
        """
        if response.status_code == 429:
            retry_after = response.headers.get("Retry-After")
            raise RateLimitError(
                "Rate limit exceeded",
                retry_after=int(retry_after) if retry_after else None,
            )

        if response.status_code == 404:
            raise NotFoundError("Memory", response.text)

        if response.status_code == 409:
            raise ConflictError("Memory conflict detected")

        if response.status_code >= 400:
            raise APIError(
                f"API error: {response.text}",
                status_code=response.status_code,
                response_body=response.text,
            )

        return response.json()

    def _request(
        self,
        method: str,
        endpoint: str,
        data: Optional[dict[str, Any]] = None,
        params: Optional[dict[str, Any]] = None,
    ) -> dict[str, Any]:
        """
        Make an HTTP request with retry logic and rate limiting.

        Args:
            method: HTTP method (GET, POST, etc.).
            endpoint: API endpoint.
            data: JSON body data.
            params: Query parameters.

        Returns:
            Parsed JSON response.
        """
        self._rate_limiter.wait_if_needed()
        url = self._build_url(endpoint)

        retry_config = Retrying(
            retry=retry_if_exception_type((httpx.RequestError, APIError)),
            stop=stop_after_attempt(self.max_retries),
            wait=wait_exponential(multiplier=1, min=1, max=10),
            reraise=True,
        )

        def _make_request() -> dict[str, Any]:
            response = self._client.request(method, url, json=data, params=params)
            return self._handle_response(response)

        try:
            return retry_config(_make_request)
        except Exception as e:
            logger.error(f"Request failed: {str(e)}")
            raise

    def add_memory(
        self,
        agent_id: str,
        content: str,
        tags: Optional[list[str]] = None,
        provenance: Optional[dict[str, Any]] = None,
        expires_at: Optional[datetime] = None,
    ) -> Memory:
        """
        Add a new memory to the system.

        Args:
            agent_id: ID of the agent adding the memory.
            content: The memory content.
            tags: Optional tags for categorization.
            provenance: Optional provenance information.
            expires_at: Optional expiration time.

        Returns:
            The created Memory object.

        Raises:
            ValidationError: If required parameters are invalid.
            APIError: If the API request fails.
        """
        if not agent_id:
            raise ValidationError("agent_id is required", field="agent_id")
        if not content:
            raise ValidationError("content is required", field="content")

        data = {
            "agent_id": agent_id,
            "content": content,
            "tags": tags or [],
        }

        if provenance:
            data["provenance"] = provenance
        if expires_at:
            data["expires_at"] = expires_at.isoformat()

        response = self._request("POST", "/memories", data=data)
        return Memory(**response)

    def search_memories(self, query: SearchQuery) -> SearchResponse:
        """
        Search for memories matching criteria.

        Args:
            query: Search query object.

        Returns:
            Search results with matching memories and scores.

        Raises:
            ValidationError: If query parameters are invalid.
            APIError: If the API request fails.
        """
        params = {
            "query": query.query,
            "limit": query.limit,
            "offset": query.offset,
        }

        if query.tags:
            params["tags"] = ",".join(query.tags)
        if query.status:
            params["status"] = query.status.value
        if query.trust_level_min:
            params["trust_level_min"] = query.trust_level_min.value
        if query.created_after:
            params["created_after"] = query.created_after.isoformat()
        if query.created_before:
            params["created_before"] = query.created_before.isoformat()

        response = self._request("GET", "/memories/search", params=params)
        return SearchResponse(**response)

    def get_memory(self, memory_id: UUID) -> Memory:
        """
        Retrieve a specific memory by ID.

        Args:
            memory_id: ID of the memory to retrieve.

        Returns:
            The Memory object.

        Raises:
            NotFoundError: If the memory is not found.
            APIError: If the API request fails.
        """
        response = self._request("GET", f"/memories/{memory_id}")
        return Memory(**response)

    def update_memory(
        self,
        memory_id: UUID,
        content: Optional[str] = None,
        tags: Optional[list[str]] = None,
        status: Optional[str] = None,
    ) -> Memory:
        """
        Update an existing memory.

        Args:
            memory_id: ID of the memory to update.
            content: New content (optional).
            tags: New tags (optional).
            status: New status (optional).

        Returns:
            The updated Memory object.

        Raises:
            NotFoundError: If the memory is not found.
            ValidationError: If the update is invalid.
            APIError: If the API request fails.
        """
        data = {}
        if content is not None:
            data["content"] = content
        if tags is not None:
            data["tags"] = tags
        if status is not None:
            data["status"] = status

        response = self._request("PATCH", f"/memories/{memory_id}", data=data)
        return Memory(**response)

    def delete_memory(self, memory_id: UUID, reason: Optional[str] = None) -> None:
        """
        Request deletion of a memory.

        Args:
            memory_id: ID of the memory to delete.
            reason: Optional reason for deletion.

        Raises:
            NotFoundError: If the memory is not found.
            APIError: If the API request fails.
        """
        data = {}
        if reason:
            data["reason"] = reason

        self._request("DELETE", f"/memories/{memory_id}", data=data)

    def verify_memory(
        self,
        memory_id: UUID,
        verification_method: Optional[str] = None,
    ) -> VerificationResult:
        """
        Verify the integrity and validity of a memory.

        Args:
            memory_id: ID of the memory to verify.
            verification_method: Optional specific verification method to use.

        Returns:
            VerificationResult with the verification outcome.

        Raises:
            NotFoundError: If the memory is not found.
            APIError: If the API request fails.
        """
        data = {}
        if verification_method:
            data["method"] = verification_method

        response = self._request(
            "POST", f"/memories/{memory_id}/verify", data=data
        )
        return VerificationResult(**response)

    def get_memory_history(
        self,
        memory_id: UUID,
        limit: int = 10,
        offset: int = 0,
    ) -> list[MemoryHistory]:
        """
        Get the change history of a memory.

        Args:
            memory_id: ID of the memory.
            limit: Maximum number of history entries to return.
            offset: Offset for pagination.

        Returns:
            List of MemoryHistory entries.

        Raises:
            NotFoundError: If the memory is not found.
            APIError: If the API request fails.
        """
        params = {"limit": limit, "offset": offset}
        response = self._request(
            "GET", f"/memories/{memory_id}/history", params=params
        )
        return [MemoryHistory(**item) for item in response.get("history", [])]

    def report_conflict(
        self,
        agent_id: str,
        memory_ids: list[UUID],
        conflict_type: str,
        description: str,
        evidence: Optional[dict[str, Any]] = None,
    ) -> ConflictReport:
        """
        Report a detected memory conflict.

        Args:
            agent_id: ID of the agent reporting the conflict.
            memory_ids: IDs of the conflicting memories.
            conflict_type: Type of conflict (e.g., CONTRADICTION, POISONING).
            description: Description of the conflict.
            evidence: Optional evidence supporting the conflict report.

        Returns:
            The ConflictReport object.

        Raises:
            ValidationError: If parameters are invalid.
            APIError: If the API request fails.
        """
        if not agent_id or not memory_ids or not conflict_type:
            raise ValidationError("agent_id, memory_ids, and conflict_type are required")

        data = {
            "agent_id": agent_id,
            "memory_ids": [str(mid) for mid in memory_ids],
            "conflict_type": conflict_type,
            "description": description,
        }

        if evidence:
            data["evidence"] = evidence

        response = self._request("POST", "/conflicts/report", data=data)
        return ConflictReport(**response)

    def request_repair(
        self,
        memory_id: UUID,
        agent_id: str,
        repair_type: str,
        description: str,
        proposed_content: Optional[str] = None,
        priority: str = "MEDIUM",
    ) -> RepairRequest:
        """
        Request repair of a conflicted or damaged memory.

        Args:
            memory_id: ID of the memory to repair.
            agent_id: ID of the agent requesting the repair.
            repair_type: Type of repair (e.g., verify, restore, supersede).
            description: Description of what needs repair.
            proposed_content: Optional proposed corrected content.
            priority: Priority level of the repair (default: MEDIUM).

        Returns:
            The RepairRequest object.

        Raises:
            ValidationError: If parameters are invalid.
            APIError: If the API request fails.
        """
        data = {
            "memory_id": str(memory_id),
            "agent_id": agent_id,
            "repair_type": repair_type,
            "description": description,
            "priority": priority,
        }

        if proposed_content:
            data["proposed_content"] = proposed_content

        response = self._request("POST", "/repairs/request", data=data)
        return RepairRequest(**response)

    def get_trust_assessment(self, memory_id: UUID) -> MemoryTrustAssessment:
        """
        Get the trust assessment for a memory.

        Args:
            memory_id: ID of the memory.

        Returns:
            MemoryTrustAssessment with trust score and factors.

        Raises:
            NotFoundError: If the memory is not found.
            APIError: If the API request fails.
        """
        response = self._request("GET", f"/memories/{memory_id}/trust-assessment")
        return MemoryTrustAssessment(**response)


class AsyncMemoryTrust:
    """
    Asynchronous client for the MemoryTrust API.

    Provides async methods for managing memories, verification, conflict resolution,
    and repair operations in the MemoryTrust system.
    """

    def __init__(
        self,
        api_base_url: str,
        api_key: str,
        timeout: float = 30.0,
        max_retries: int = 3,
        calls_per_minute: int = 60,
    ):
        """
        Initialize the AsyncMemoryTrust client.

        Args:
            api_base_url: Base URL of the MemoryTrust API.
            api_key: API key for authentication.
            timeout: Request timeout in seconds.
            max_retries: Maximum number of retries for failed requests.
            calls_per_minute: Rate limit for API calls.

        Raises:
            ValidationError: If parameters are invalid.
        """
        if not api_base_url:
            raise ValidationError("api_base_url is required", field="api_base_url")
        if not api_key:
            raise ValidationError("api_key is required", field="api_key")

        self.api_base_url = api_base_url.rstrip("/")
        self.api_key = api_key
        self.timeout = timeout
        self.max_retries = max_retries
        self._rate_limiter = RateLimiter(calls_per_minute)
        self._client = httpx.AsyncClient(
            timeout=timeout,
            headers={"Authorization": f"Bearer {api_key}", "User-Agent": "memorytrust-python-sdk/1.0"},
        )

    async def close(self) -> None:
        """Close the HTTP client."""
        await self._client.aclose()

    async def __aenter__(self) -> "AsyncMemoryTrust":
        """Async context manager entry."""
        return self

    async def __aexit__(self, exc_type: Any, exc_val: Any, exc_tb: Any) -> None:
        """Async context manager exit."""
        await self.close()

    def _build_url(self, endpoint: str) -> str:
        """Build full URL from endpoint."""
        return f"{self.api_base_url}/api/v1{endpoint}"

    def _handle_response(self, response: httpx.Response) -> dict[str, Any]:
        """Handle HTTP response and raise appropriate exceptions."""
        if response.status_code == 429:
            retry_after = response.headers.get("Retry-After")
            raise RateLimitError(
                "Rate limit exceeded",
                retry_after=int(retry_after) if retry_after else None,
            )

        if response.status_code == 404:
            raise NotFoundError("Memory", response.text)

        if response.status_code == 409:
            raise ConflictError("Memory conflict detected")

        if response.status_code >= 400:
            raise APIError(
                f"API error: {response.text}",
                status_code=response.status_code,
                response_body=response.text,
            )

        return response.json()

    async def _request(
        self,
        method: str,
        endpoint: str,
        data: Optional[dict[str, Any]] = None,
        params: Optional[dict[str, Any]] = None,
    ) -> dict[str, Any]:
        """
        Make an async HTTP request with retry logic and rate limiting.

        Args:
            method: HTTP method (GET, POST, etc.).
            endpoint: API endpoint.
            data: JSON body data.
            params: Query parameters.

        Returns:
            Parsed JSON response.
        """
        await self._rate_limiter.wait_if_needed_async()
        url = self._build_url(endpoint)

        async def _make_request() -> dict[str, Any]:
            response = await self._client.request(method, url, json=data, params=params)
            return self._handle_response(response)

        try:
            async for attempt in AsyncRetrying(
                retry=retry_if_exception_type((httpx.RequestError, APIError)),
                stop=stop_after_attempt(self.max_retries),
                wait=wait_exponential(multiplier=1, min=1, max=10),
                reraise=True,
            ):
                with attempt:
                    return await _make_request()
        except Exception as e:
            logger.error(f"Async request failed: {str(e)}")
            raise

    async def add_memory(
        self,
        agent_id: str,
        content: str,
        tags: Optional[list[str]] = None,
        provenance: Optional[dict[str, Any]] = None,
        expires_at: Optional[datetime] = None,
    ) -> Memory:
        """Add a new memory to the system asynchronously."""
        if not agent_id:
            raise ValidationError("agent_id is required", field="agent_id")
        if not content:
            raise ValidationError("content is required", field="content")

        data = {
            "agent_id": agent_id,
            "content": content,
            "tags": tags or [],
        }

        if provenance:
            data["provenance"] = provenance
        if expires_at:
            data["expires_at"] = expires_at.isoformat()

        response = await self._request("POST", "/memories", data=data)
        return Memory(**response)

    async def search_memories(self, query: SearchQuery) -> SearchResponse:
        """Search for memories matching criteria asynchronously."""
        params = {
            "query": query.query,
            "limit": query.limit,
            "offset": query.offset,
        }

        if query.tags:
            params["tags"] = ",".join(query.tags)
        if query.status:
            params["status"] = query.status.value
        if query.trust_level_min:
            params["trust_level_min"] = query.trust_level_min.value
        if query.created_after:
            params["created_after"] = query.created_after.isoformat()
        if query.created_before:
            params["created_before"] = query.created_before.isoformat()

        response = await self._request("GET", "/memories/search", params=params)
        return SearchResponse(**response)

    async def get_memory(self, memory_id: UUID) -> Memory:
        """Retrieve a specific memory by ID asynchronously."""
        response = await self._request("GET", f"/memories/{memory_id}")
        return Memory(**response)

    async def update_memory(
        self,
        memory_id: UUID,
        content: Optional[str] = None,
        tags: Optional[list[str]] = None,
        status: Optional[str] = None,
    ) -> Memory:
        """Update an existing memory asynchronously."""
        data = {}
        if content is not None:
            data["content"] = content
        if tags is not None:
            data["tags"] = tags
        if status is not None:
            data["status"] = status

        response = await self._request("PATCH", f"/memories/{memory_id}", data=data)
        return Memory(**response)

    async def delete_memory(
        self, memory_id: UUID, reason: Optional[str] = None
    ) -> None:
        """Request deletion of a memory asynchronously."""
        data = {}
        if reason:
            data["reason"] = reason

        await self._request("DELETE", f"/memories/{memory_id}", data=data)

    async def verify_memory(
        self,
        memory_id: UUID,
        verification_method: Optional[str] = None,
    ) -> VerificationResult:
        """Verify the integrity and validity of a memory asynchronously."""
        data = {}
        if verification_method:
            data["method"] = verification_method

        response = await self._request(
            "POST", f"/memories/{memory_id}/verify", data=data
        )
        return VerificationResult(**response)

    async def get_memory_history(
        self,
        memory_id: UUID,
        limit: int = 10,
        offset: int = 0,
    ) -> list[MemoryHistory]:
        """Get the change history of a memory asynchronously."""
        params = {"limit": limit, "offset": offset}
        response = await self._request(
            "GET", f"/memories/{memory_id}/history", params=params
        )
        return [MemoryHistory(**item) for item in response.get("history", [])]

    async def report_conflict(
        self,
        agent_id: str,
        memory_ids: list[UUID],
        conflict_type: str,
        description: str,
        evidence: Optional[dict[str, Any]] = None,
    ) -> ConflictReport:
        """Report a detected memory conflict asynchronously."""
        if not agent_id or not memory_ids or not conflict_type:
            raise ValidationError("agent_id, memory_ids, and conflict_type are required")

        data = {
            "agent_id": agent_id,
            "memory_ids": [str(mid) for mid in memory_ids],
            "conflict_type": conflict_type,
            "description": description,
        }

        if evidence:
            data["evidence"] = evidence

        response = await self._request("POST", "/conflicts/report", data=data)
        return ConflictReport(**response)

    async def request_repair(
        self,
        memory_id: UUID,
        agent_id: str,
        repair_type: str,
        description: str,
        proposed_content: Optional[str] = None,
        priority: str = "MEDIUM",
    ) -> RepairRequest:
        """Request repair of a conflicted or damaged memory asynchronously."""
        data = {
            "memory_id": str(memory_id),
            "agent_id": agent_id,
            "repair_type": repair_type,
            "description": description,
            "priority": priority,
        }

        if proposed_content:
            data["proposed_content"] = proposed_content

        response = await self._request("POST", "/repairs/request", data=data)
        return RepairRequest(**response)

    async def get_trust_assessment(
        self, memory_id: UUID
    ) -> MemoryTrustAssessment:
        """Get the trust assessment for a memory asynchronously."""
        response = await self._request(
            "GET", f"/memories/{memory_id}/trust-assessment"
        )
        return MemoryTrustAssessment(**response)
