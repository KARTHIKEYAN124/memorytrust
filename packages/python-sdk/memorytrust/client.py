"""HTTP clients for the Spring MemoryTrust API and its local Next.js demo."""
import asyncio
import time
from datetime import datetime, timezone
from typing import Any, Optional
from uuid import uuid4

import httpx

from memorytrust.exceptions import APIError, ConflictError, NotFoundError, RateLimitError, TimeoutError, ValidationError
from memorytrust.models import (
    AuthResponse, ConflictReport, ConflictResolution, Memory, MemoryHistory,
    MemoryTrustAssessment, RepairRequest, SearchQuery, SearchResponse, VerificationResult,
)


def _memory(value: dict[str, Any]) -> Memory:
    value = dict(value)
    provenance = value.get("provenance")
    if provenance and "capturedAt" not in provenance and provenance.get("timestamp"):
        provenance = {**provenance, "capturedAt": provenance["timestamp"]}
        value["provenance"] = provenance
    return Memory.model_validate(value)


def _conflict(value: dict[str, Any]) -> ConflictReport:
    value = dict(value)
    if "memoryIds" not in value:
        value["memoryIds"] = [value[key] for key in ("primaryMemoryId", "conflictingMemoryId") if value.get(key) is not None]
    if "reportedAt" not in value:
        value["reportedAt"] = value.get("detectedAt") or value.get("createdAt")
    return ConflictReport.model_validate(value)


def _repair(value: dict[str, Any]) -> RepairRequest:
    value = dict(value)
    value.setdefault("requestedAt", value.get("createdAt") or value.get("startedAt"))
    value.setdefault("repairType", value.get("strategy", ""))
    value.setdefault("description", value.get("reasoning", ""))
    value.setdefault("proposedContent", value.get("proposedCorrection"))
    return RepairRequest.model_validate(value)


def _page_items(response: Any) -> tuple[list[dict[str, Any]], int]:
    if isinstance(response, list):
        return response, len(response)
    items = response.get("content", response.get("data", response.get("memories", [])))
    return items, response.get("totalElements", response.get("total", response.get("totalCount", len(items))))


class _BaseClient:
    def __init__(self, api_base_url: Optional[str], api_key: Optional[str], timeout: float,
                 max_retries: int, calls_per_minute: int, *, base_url: Optional[str],
                 workspace_id: Optional[int], demo: bool, session_token: Optional[str]) -> None:
        url = api_base_url or base_url
        if not url:
            raise ValidationError("api_base_url (or base_url) is required", field="api_base_url")
        if max_retries < 1:
            raise ValidationError("max_retries must be at least 1", field="max_retries")
        self.api_base_url = url.rstrip("/")
        self.api_key = api_key
        self.timeout = timeout
        self.max_retries = max_retries
        self.workspace_id = workspace_id
        self.demo = demo
        self._min_interval = 60.0 / calls_per_minute
        self._last_call = 0.0
        headers = {"User-Agent": "memorytrust-python-sdk/1.0"}
        if api_key:
            headers["Authorization"] = f"Bearer {api_key}"
        if session_token:
            headers["Cookie"] = f"memorytrust_token={session_token}"

    def _url(self, endpoint: str) -> str:
        return f"{self.api_base_url}/api/v1{endpoint}"

    def _workspace(self, workspace_id: Optional[int]) -> int:
        value = workspace_id if workspace_id is not None else self.workspace_id
        if value is None:
            raise ValidationError("workspace_id is required by the Spring API", field="workspace_id")
        return value

    def _handle(self, response: httpx.Response) -> Any:
        if response.status_code == 429:
            retry_after = response.headers.get("Retry-After")
            raise RateLimitError("Rate limit exceeded", int(retry_after) if retry_after else None)
        if response.status_code == 404:
            raise NotFoundError("Resource", response.url.path)
        if response.status_code == 409:
            raise ConflictError("Memory conflict detected")
        if response.status_code >= 400:
            raise APIError(f"API error: {response.text}", response.status_code, response.text)
        if response.status_code == 204 or not response.content:
            return {}
        result = response.json()
        if isinstance(result, dict) and result.get("success") is False:
            error = result.get("error", {})
            raise APIError(error.get("message", str(error)) if isinstance(error, dict) else str(error), response.status_code, response.text)
        if isinstance(result, dict) and result.get("success") is True and "data" in result:
            return result["data"]
        return result

    def _set_auth(self, response: Any) -> AuthResponse:
        auth = AuthResponse.model_validate(response or {})
        if auth.user:
            auth.user_id = str(auth.user.get("id", ""))
            auth.email = auth.user.get("email")
            auth.username = auth.user.get("name")
        if auth.access_token:
            self.api_key = auth.access_token
            self._client.headers["Authorization"] = f"Bearer {auth.access_token}"
        return auth

    def _register_data(self, username: str, email: str, password: str,
                       first_name: Optional[str], last_name: Optional[str],
                       name: Optional[str], confirm_password: Optional[str]) -> dict[str, Any]:
        return {"username": username, "email": email, "password": password,
                "firstName": first_name, "lastName": last_name,
                "name": name or " ".join(filter(None, (first_name, last_name))) or username,
                "confirmPassword": confirm_password or password}

    def _login_data(self, username_or_email: str, password: str) -> dict[str, Any]:
        return {"usernameOrEmail": username_or_email, "email": username_or_email, "password": password}

    def _add_data(self, agent_id: str, content: str, tags: Optional[list[str]],
                  provenance: Optional[dict[str, Any]], expires_at: Optional[datetime],
                  workspace_id: Optional[int], external_id: Optional[str],
                  metadata: Optional[dict[str, str]]) -> dict[str, Any]:
        if not agent_id:
            raise ValidationError("agent_id is required", field="agent_id")
        if not content:
            raise ValidationError("content is required", field="content")
        data: dict[str, Any] = {"agentId": agent_id, "content": content, "tags": tags or [],
                                "externalId": external_id or str(uuid4())}
        workspace = workspace_id if workspace_id is not None else self.workspace_id
        if workspace is not None:
            data["workspaceId"] = workspace
        if provenance:
            data["sourceContext"] = provenance.get("sourceContext", provenance.get("source_context", str(provenance)))
        if expires_at:
            data["expiresAt"] = expires_at.isoformat()
        if metadata is not None:
            data["metadata"] = metadata
        return data

    def _search_response(self, response: Any, query: SearchQuery) -> SearchResponse:
        if isinstance(response, dict) and "memories" in response:
            return SearchResponse.model_validate(response)
        items, total = _page_items(response)
        memories = [_memory(item) for item in items]
        if not self.demo:
            lowered = query.query.lower()
            memories = [m for m in memories if lowered in m.content.lower()
                        and (not query.tags or set(query.tags).intersection(m.tags))
                        and (not query.status or m.status == query.status.value)]
            total = len(memories)
        return SearchResponse(memories=memories, total_count=total, limit=query.limit,
                              offset=query.offset)

    def _history(self, response: Any, memory_id: Any) -> list[MemoryHistory]:
        events = response if isinstance(response, list) else response.get("history", response.get("versions", []))
        result = []
        for index, event in enumerate(events):
            if "eventType" in event or "actionDescription" in event:
                event = {"memoryId": event.get("memoryId", memory_id), "version": index + 1,
                         "content": event.get("newValue") or "", "changedBy": event.get("actor", ""),
                         "changeReason": event.get("actionDescription") or event.get("eventType", ""),
                         "changedAt": event.get("createdAt"), "metadata": event.get("metadata", {})}
            result.append(MemoryHistory.model_validate(event))
        return result


class MemoryTrust(_BaseClient):
    """Synchronous client targeting Spring's `/api/v1` API."""
    def __init__(self, api_base_url: Optional[str] = None, api_key: Optional[str] = None,
                 timeout: float = 30.0, max_retries: int = 3, calls_per_minute: int = 60, *,
                 base_url: Optional[str] = None, workspace_id: Optional[int] = None,
                 demo: bool = False, session_token: Optional[str] = None,
                 transport: Optional[httpx.BaseTransport] = None) -> None:
        super().__init__(api_base_url, api_key, timeout, max_retries, calls_per_minute,
                         base_url=base_url, workspace_id=workspace_id, demo=demo, session_token=session_token)
        headers = {"User-Agent": "memorytrust-python-sdk/1.0"}
        if api_key:
            headers["Authorization"] = f"Bearer {api_key}"
        if session_token:
            headers["Cookie"] = f"memorytrust_token={session_token}"
        self._client = httpx.Client(timeout=timeout, headers=headers, transport=transport)

    def close(self) -> None:
        self._client.close()

    def __enter__(self) -> "MemoryTrust":
        return self

    def __exit__(self, exc_type: Any, exc_val: Any, exc_tb: Any) -> None:
        self.close()

    def _request(self, method: str, endpoint: str, data: Optional[dict[str, Any]] = None,
                 params: Optional[dict[str, Any]] = None) -> Any:
        for attempt in range(self.max_retries):
            elapsed = time.monotonic() - self._last_call
            if elapsed < self._min_interval:
                time.sleep(self._min_interval - elapsed)
            self._last_call = time.monotonic()
            try:
                response = self._client.request(method, self._url(endpoint), json=data,
                                                params={k: v for k, v in (params or {}).items() if v is not None})
                return self._handle(response)
            except httpx.TimeoutException as exc:
                if attempt + 1 == self.max_retries:
                    raise TimeoutError(f"Request timed out after {self.timeout} seconds", self.timeout) from exc
            except httpx.RequestError:
                if attempt + 1 == self.max_retries:
                    raise
            except APIError as exc:
                if exc.status_code is None or exc.status_code < 500 or attempt + 1 == self.max_retries:
                    raise
            time.sleep(min(2 ** attempt, 10))
        raise AssertionError("unreachable")

    def register(self, username: str, email: str, password: str, first_name: Optional[str] = None,
                 last_name: Optional[str] = None, *, name: Optional[str] = None,
                 confirm_password: Optional[str] = None) -> AuthResponse:
        return self._set_auth(self._request("POST", "/auth/register", self._register_data(
            username, email, password, first_name, last_name, name, confirm_password)))

    def login(self, username_or_email: str, password: str) -> AuthResponse:
        return self._set_auth(self._request("POST", "/auth/login", self._login_data(username_or_email, password)))

    def logout(self) -> None:
        self._request("POST", "/auth/logout", {})
        self._client.headers.pop("Authorization", None)
        self._client.cookies.clear()
        self.api_key = None

    def add_memory(self, agent_id: str, content: str, tags: Optional[list[str]] = None,
                   provenance: Optional[dict[str, Any]] = None, expires_at: Optional[datetime] = None,
                   workspace_id: Optional[int] = None, external_id: Optional[str] = None,
                   metadata: Optional[dict[str, str]] = None) -> Memory:
        data = self._add_data(agent_id, content, tags, provenance, expires_at, workspace_id, external_id, metadata)
        return _memory(self._request("POST", "/memories", data))

    def list_memories(self, workspace_id: Optional[int] = None, page: int = 0, size: int = 20) -> list[Memory]:
        if self.demo:
            response = self._request("GET", "/memories", params={"page": page + 1, "limit": size})
        else:
            response = self._request("GET", f"/memories/workspace/{self._workspace(workspace_id)}",
                                     params={"page": page, "size": size})
        items, _ = _page_items(response)
        return [_memory(item) for item in items]

    def search_memories(self, query: SearchQuery, workspace_id: Optional[int] = None) -> SearchResponse:
        if self.demo:
            response = self._request("GET", "/memories/search", params={"query": query.query,
                "limit": query.limit, "offset": query.offset, "tags": ",".join(query.tags) or None,
                "status": query.status.value if query.status else None})
        else:
            workspace = self._workspace(workspace_id)
            response = self._request("GET", f"/memories/workspace/{workspace}",
                                     params={"page": query.offset // query.limit, "size": query.limit})
        return self._search_response(response, query)

    def get_memory(self, memory_id: Any, workspace_id: Optional[int] = None) -> Memory:
        params = {} if self.demo else {"workspaceId": self._workspace(workspace_id)}
        return _memory(self._request("GET", f"/memories/{memory_id}", params=params))

    def update_memory(self, memory_id: Any, content: Optional[str] = None, tags: Optional[list[str]] = None,
                      status: Optional[str] = None, workspace_id: Optional[int] = None, *,
                      summary: Optional[str] = None, category: Optional[str] = None,
                      metadata: Optional[dict[str, str]] = None, change_reason: Optional[str] = None) -> Memory:
        data = {key: value for key, value in {"content": content, "tags": tags, "status": status,
                "summary": summary, "category": category, "metadata": metadata,
                "changeReason": change_reason}.items() if value is not None}
        params = {} if self.demo else {"workspaceId": self._workspace(workspace_id)}
        return _memory(self._request("PUT", f"/memories/{memory_id}", data, params))

    def delete_memory(self, memory_id: Any, reason: Optional[str] = None,
                      workspace_id: Optional[int] = None) -> None:
        params = {} if self.demo else {"workspaceId": self._workspace(workspace_id)}
        self._request("DELETE", f"/memories/{memory_id}", {"reason": reason} if reason else {}, params)

    def verify_memory(self, memory_id: Any, verification_method: Optional[str] = None,
                      workspace_id: Optional[int] = None, approved: bool = True) -> VerificationResult:
        self._request("POST", f"/memories/{memory_id}/validate", {},
                      {"approved": approved, **({} if self.demo else {"workspaceId": self._workspace(workspace_id)})})
        return VerificationResult(memory_id=str(memory_id), verification_method=verification_method or "SOURCE_VALIDATION",
                                  is_valid=approved, verified_at=datetime.now(timezone.utc))

    def get_memory_history(self, memory_id: Any, limit: int = 10, offset: int = 0) -> list[MemoryHistory]:
        return self._history(self._request("GET", f"/memories/{memory_id}/audit-trail"), memory_id)[offset:offset + limit]

    def list_conflicts(self, workspace_id: Optional[int] = None, status: str = "UNRESOLVED",
                       page: int = 0, size: int = 20) -> list[ConflictReport]:
        if self.demo:
            response = self._request("GET", "/conflicts", params={"page": page + 1, "limit": size})
        else:
            response = self._request("GET", f"/conflicts/workspace/{self._workspace(workspace_id)}",
                                     params={"status": status, "page": page, "size": size})
        items, _ = _page_items(response)
        return [_conflict(item) for item in items]

    def report_conflict(self, agent_id: str, memory_ids: list[Any], conflict_type: str,
                        description: str, evidence: Optional[dict[str, Any]] = None) -> ConflictReport:
        """Return a conflict auto-detected by Spring for the first supplied memory."""
        if not agent_id or not memory_ids or not conflict_type:
            raise ValidationError("agent_id, memory_ids, and conflict_type are required")
        response = self._request("GET", f"/conflicts/memory/{memory_ids[0]}")
        conflicts = [_conflict(item) for item in response]
        matches = [item for item in conflicts if item.conflict_type == conflict_type]
        if not matches:
            raise NotFoundError("Conflict", str(memory_ids[0]))
        return matches[0]

    def resolve_conflict(self, conflict_id: Any, strategy: str, rationale: Optional[str] = None) -> ConflictResolution:
        data: dict[str, Any] = {"strategy": strategy, "rationale": rationale}
        if self.demo:
            data = {"resolution": {"RETAIN_PRIMARY": "keep_primary", "RETAIN_CONFLICTING": "keep_conflicting"}.get(strategy, strategy.lower())}
        else:
            data["conflictId"] = conflict_id
        response = self._request("POST", f"/conflicts/{conflict_id}/resolve", data)
        if self.demo:
            response = {"conflictId": response["id"], "status": response["status"], "strategy": strategy,
                        "resolvedAt": response.get("resolvedAt"), "description": response.get("description")}
        return ConflictResolution.model_validate(response)

    def request_repair(self, memory_id: Any, agent_id: str, repair_type: str, description: str,
                       proposed_content: Optional[str] = None, priority: str = "MEDIUM") -> RepairRequest:
        response = self._request("POST", "/repairs", {"memoryId": memory_id, "reason": description,
            "strategy": repair_type, "evidence": proposed_content, "requiresApproval": priority == "HIGH"},
            {} if self.demo else {"userId": agent_id})
        return _repair(response)

    def get_trust_assessment(self, memory_id: Any, workspace_id: Optional[int] = None) -> MemoryTrustAssessment:
        memory = self.get_memory(memory_id, workspace_id)
        return MemoryTrustAssessment(memory_id=memory.id, trust_score=memory.trust_score or 0,
            trust_level=memory.trust_level or "UNKNOWN", assessed_at=memory.updated_at)


class AsyncMemoryTrust(_BaseClient):
    """Asynchronous counterpart of :class:`MemoryTrust`."""
    def __init__(self, api_base_url: Optional[str] = None, api_key: Optional[str] = None,
                 timeout: float = 30.0, max_retries: int = 3, calls_per_minute: int = 60, *,
                 base_url: Optional[str] = None, workspace_id: Optional[int] = None,
                 demo: bool = False, session_token: Optional[str] = None,
                 transport: Optional[httpx.AsyncBaseTransport] = None) -> None:
        super().__init__(api_base_url, api_key, timeout, max_retries, calls_per_minute,
                         base_url=base_url, workspace_id=workspace_id, demo=demo, session_token=session_token)
        headers = {"User-Agent": "memorytrust-python-sdk/1.0"}
        if api_key:
            headers["Authorization"] = f"Bearer {api_key}"
        if session_token:
            headers["Cookie"] = f"memorytrust_token={session_token}"
        self._client = httpx.AsyncClient(timeout=timeout, headers=headers, transport=transport)

    async def close(self) -> None:
        await self._client.aclose()

    async def __aenter__(self) -> "AsyncMemoryTrust":
        return self

    async def __aexit__(self, exc_type: Any, exc_val: Any, exc_tb: Any) -> None:
        await self.close()

    async def _request(self, method: str, endpoint: str, data: Optional[dict[str, Any]] = None,
                       params: Optional[dict[str, Any]] = None) -> Any:
        for attempt in range(self.max_retries):
            elapsed = time.monotonic() - self._last_call
            if elapsed < self._min_interval:
                await asyncio.sleep(self._min_interval - elapsed)
            self._last_call = time.monotonic()
            try:
                response = await self._client.request(method, self._url(endpoint), json=data,
                    params={k: v for k, v in (params or {}).items() if v is not None})
                return self._handle(response)
            except httpx.TimeoutException as exc:
                if attempt + 1 == self.max_retries:
                    raise TimeoutError(f"Request timed out after {self.timeout} seconds", self.timeout) from exc
            except httpx.RequestError:
                if attempt + 1 == self.max_retries:
                    raise
            except APIError as exc:
                if exc.status_code is None or exc.status_code < 500 or attempt + 1 == self.max_retries:
                    raise
            await asyncio.sleep(min(2 ** attempt, 10))
        raise AssertionError("unreachable")

    async def register(self, username: str, email: str, password: str, first_name: Optional[str] = None,
                       last_name: Optional[str] = None, *, name: Optional[str] = None,
                       confirm_password: Optional[str] = None) -> AuthResponse:
        return self._set_auth(await self._request("POST", "/auth/register", self._register_data(
            username, email, password, first_name, last_name, name, confirm_password)))

    async def login(self, username_or_email: str, password: str) -> AuthResponse:
        return self._set_auth(await self._request("POST", "/auth/login", self._login_data(username_or_email, password)))

    async def logout(self) -> None:
        await self._request("POST", "/auth/logout", {})
        self._client.headers.pop("Authorization", None)
        self._client.cookies.clear()
        self.api_key = None

    async def add_memory(self, agent_id: str, content: str, tags: Optional[list[str]] = None,
                         provenance: Optional[dict[str, Any]] = None, expires_at: Optional[datetime] = None,
                         workspace_id: Optional[int] = None, external_id: Optional[str] = None,
                         metadata: Optional[dict[str, str]] = None) -> Memory:
        data = self._add_data(agent_id, content, tags, provenance, expires_at, workspace_id, external_id, metadata)
        return _memory(await self._request("POST", "/memories", data))

    async def list_memories(self, workspace_id: Optional[int] = None, page: int = 0, size: int = 20) -> list[Memory]:
        response = await self._request("GET", "/memories" if self.demo else f"/memories/workspace/{self._workspace(workspace_id)}",
            params={"page": page + 1, "limit": size} if self.demo else {"page": page, "size": size})
        return [_memory(item) for item in _page_items(response)[0]]

    async def search_memories(self, query: SearchQuery, workspace_id: Optional[int] = None) -> SearchResponse:
        response = await self._request("GET", "/memories/search" if self.demo else f"/memories/workspace/{self._workspace(workspace_id)}",
            params={"query": query.query, "limit": query.limit, "offset": query.offset} if self.demo else
                   {"page": query.offset // query.limit, "size": query.limit})
        return self._search_response(response, query)

    async def get_memory(self, memory_id: Any, workspace_id: Optional[int] = None) -> Memory:
        return _memory(await self._request("GET", f"/memories/{memory_id}",
            params={} if self.demo else {"workspaceId": self._workspace(workspace_id)}))

    async def update_memory(self, memory_id: Any, content: Optional[str] = None, tags: Optional[list[str]] = None,
                            status: Optional[str] = None, workspace_id: Optional[int] = None, *,
                            summary: Optional[str] = None, category: Optional[str] = None,
                            metadata: Optional[dict[str, str]] = None, change_reason: Optional[str] = None) -> Memory:
        data = {key: value for key, value in {"content": content, "tags": tags, "status": status,
                "summary": summary, "category": category, "metadata": metadata,
                "changeReason": change_reason}.items() if value is not None}
        return _memory(await self._request("PUT", f"/memories/{memory_id}", data,
            {} if self.demo else {"workspaceId": self._workspace(workspace_id)}))

    async def delete_memory(self, memory_id: Any, reason: Optional[str] = None,
                            workspace_id: Optional[int] = None) -> None:
        await self._request("DELETE", f"/memories/{memory_id}", {"reason": reason} if reason else {},
            {} if self.demo else {"workspaceId": self._workspace(workspace_id)})

    async def verify_memory(self, memory_id: Any, verification_method: Optional[str] = None,
                            workspace_id: Optional[int] = None, approved: bool = True) -> VerificationResult:
        await self._request("POST", f"/memories/{memory_id}/validate", {},
            {"approved": approved, **({} if self.demo else {"workspaceId": self._workspace(workspace_id)})})
        return VerificationResult(memory_id=str(memory_id), verification_method=verification_method or "SOURCE_VALIDATION",
                                  is_valid=approved, verified_at=datetime.now(timezone.utc))

    async def get_memory_history(self, memory_id: Any, limit: int = 10, offset: int = 0) -> list[MemoryHistory]:
        return self._history(await self._request("GET", f"/memories/{memory_id}/audit-trail"), memory_id)[offset:offset + limit]

    async def list_conflicts(self, workspace_id: Optional[int] = None, status: str = "UNRESOLVED",
                             page: int = 0, size: int = 20) -> list[ConflictReport]:
        response = await self._request("GET", "/conflicts" if self.demo else f"/conflicts/workspace/{self._workspace(workspace_id)}",
            params={"page": page + 1, "limit": size} if self.demo else {"status": status, "page": page, "size": size})
        return [_conflict(item) for item in _page_items(response)[0]]

    async def report_conflict(self, agent_id: str, memory_ids: list[Any], conflict_type: str,
                              description: str, evidence: Optional[dict[str, Any]] = None) -> ConflictReport:
        if not agent_id or not memory_ids or not conflict_type:
            raise ValidationError("agent_id, memory_ids, and conflict_type are required")
        response = await self._request("GET", f"/conflicts/memory/{memory_ids[0]}")
        matches = [_conflict(item) for item in response if item.get("conflictType") == conflict_type]
        if not matches:
            raise NotFoundError("Conflict", str(memory_ids[0]))
        return matches[0]

    async def resolve_conflict(self, conflict_id: Any, strategy: str, rationale: Optional[str] = None) -> ConflictResolution:
        data: dict[str, Any] = {"strategy": strategy, "rationale": rationale, "conflictId": conflict_id}
        if self.demo:
            data = {"resolution": {"RETAIN_PRIMARY": "keep_primary", "RETAIN_CONFLICTING": "keep_conflicting"}.get(strategy, strategy.lower())}
        response = await self._request("POST", f"/conflicts/{conflict_id}/resolve", data)
        if self.demo:
            response = {"conflictId": response["id"], "status": response["status"], "strategy": strategy,
                        "resolvedAt": response.get("resolvedAt"), "description": response.get("description")}
        return ConflictResolution.model_validate(response)

    async def request_repair(self, memory_id: Any, agent_id: str, repair_type: str, description: str,
                             proposed_content: Optional[str] = None, priority: str = "MEDIUM") -> RepairRequest:
        response = await self._request("POST", "/repairs", {"memoryId": memory_id, "reason": description,
            "strategy": repair_type, "evidence": proposed_content, "requiresApproval": priority == "HIGH"},
            {} if self.demo else {"userId": agent_id})
        return _repair(response)

    async def get_trust_assessment(self, memory_id: Any, workspace_id: Optional[int] = None) -> MemoryTrustAssessment:
        memory = await self.get_memory(memory_id, workspace_id)
        return MemoryTrustAssessment(memory_id=memory.id, trust_score=memory.trust_score or 0,
            trust_level=memory.trust_level or "UNKNOWN", assessed_at=memory.updated_at)
