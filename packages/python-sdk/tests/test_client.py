"""Transport tests for the Spring and demo HTTP contracts."""
import json
from datetime import datetime, timezone

import httpx
import pytest

from memorytrust import AsyncMemoryTrust, MemoryTrust
from memorytrust.exceptions import APIError, TimeoutError
from memorytrust.models import SearchQuery

NOW = "2026-12-30T12:00:00"
MEMORY = {"id": 11, "externalId": "external-11", "workspaceId": 7, "agentId": "agent-1",
          "content": "coffee", "status": "ACTIVE", "trustScore": 0.8,
          "trustLevel": "HIGH", "tags": ["preference"], "createdAt": NOW, "updatedAt": NOW}


def client(handler, **kwargs):
    transport = httpx.MockTransport(handler)
    return MemoryTrust(base_url="http://core", workspace_id=7, calls_per_minute=1000000,
                       transport=transport, **kwargs)


def test_add_and_get_memory_use_spring_camel_case_and_workspace_query():
    requests = []
    def handler(request):
        requests.append(request)
        if request.method == "POST":
            assert request.url.path == "/api/v1/memories"
            body = json.loads(request.content)
            assert body["workspaceId"] == 7 and body["agentId"] == "agent-1"
            assert body["externalId"] and "agent_id" not in body
            return httpx.Response(201, json=MEMORY)
        assert request.url.params["workspaceId"] == "7"
        return httpx.Response(200, json=MEMORY)
    with client(handler) as api:
        memory = api.add_memory("agent-1", "coffee", tags=["preference"])
        assert memory.id == "11" and memory.workspace_id == 7 and memory.trust_score == 0.8
        assert memory.created_at == datetime(2026, 12, 30, 12, 0)
        assert api.get_memory("11").external_id == "external-11"
    assert [r.method for r in requests] == ["POST", "GET"]


def test_list_update_validate_and_audit_trail_are_real_spring_endpoints():
    calls = []
    def handler(request):
        calls.append((request.method, request.url.path, request.url.params))
        if request.url.path.endswith("/audit-trail"):
            return httpx.Response(200, json=[{"id": 1, "eventId": "evt", "memoryId": 11,
                "workspaceId": 7, "eventType": "UPDATED", "actor": "tester",
                "actionDescription": "content changed", "newValue": "tea", "createdAt": NOW}])
        if request.method == "PUT":
            assert request.url.params["workspaceId"] == "7"
            assert json.loads(request.content) == {"content": "tea", "tags": ["drink"]}
            return httpx.Response(200, json={**MEMORY, "content": "tea"})
        if request.method == "POST":
            assert request.url.params["approved"] == "true"
            assert request.url.params["workspaceId"] == "7"
            return httpx.Response(200)
        return httpx.Response(200, json={"content": [MEMORY], "totalElements": 1,
                                         "number": 0, "size": 20, "totalPages": 1})
    with client(handler) as api:
        assert api.list_memories()[0].trust_level == "HIGH"
        assert api.update_memory(11, content="tea", tags=["drink"]).content == "tea"
        assert api.verify_memory(11).is_valid
        history = api.get_memory_history(11)
        assert history[0].changed_by == "tester" and history[0].content == "tea"
    assert [call[:2] for call in calls] == [
        ("GET", "/api/v1/memories/workspace/7"),
        ("PUT", "/api/v1/memories/11"),
        ("POST", "/api/v1/memories/11/validate"),
        ("GET", "/api/v1/memories/11/audit-trail"),
    ]


def test_search_conflict_resolution_and_repair_parse_dtos():
    def handler(request):
        path = request.url.path
        if path == "/api/v1/memories/workspace/7":
            return httpx.Response(200, json={"content": [MEMORY, {**MEMORY, "id": 12, "content": "tea"}],
                                             "totalElements": 2})
        if path == "/api/v1/conflicts/workspace/7":
            return httpx.Response(200, json={"content": [{"id": 4, "primaryMemoryId": 11,
                "conflictingMemoryId": 12, "conflictType": "INCONSISTENT_FACTS", "status": "UNRESOLVED",
                "similarityScore": 0.4, "description": "different drinks", "detectedAt": NOW}]})
        if path == "/api/v1/conflicts/4/resolve":
            assert json.loads(request.content) == {"strategy": "RETAIN_PRIMARY", "rationale": "source", "conflictId": "4"}
            return httpx.Response(200, json={"conflictId": 4, "status": "RESOLVED",
                "strategy": "RETAIN_PRIMARY", "retainedMemoryId": 11, "supersededMemoryId": 12,
                "resolvedAt": NOW})
        assert path == "/api/v1/repairs"
        assert request.url.params["userId"] == "agent-1"
        assert json.loads(request.content)["memoryId"] == "11"
        return httpx.Response(201, json={"id": 5, "jobId": "job-5", "memoryId": 11, "workspaceId": 7,
            "status": "PENDING", "strategy": "VALIDATION", "reasoning": "check", "createdAt": NOW})
    with client(handler) as api:
        result = api.search_memories(SearchQuery(query="coffee"))
        assert result.total_count == 1 and result.memories[0].id == "11"
        conflict = api.list_conflicts()[0]
        assert conflict.id == "4" and conflict.memory_ids == ["11", "12"]
        resolution = api.resolve_conflict("4", "RETAIN_PRIMARY", "source")
        assert resolution.retained_memory_id == "11"
        repair = api.request_repair("11", "agent-1", "VALIDATION", "check")
        assert repair.job_id == "job-5" and repair.requested_at is not None


def test_auth_and_demo_envelope_cookie_support():
    calls = []
    def handler(request):
        calls.append(request)
        if request.url.path.endswith("/auth/register"):
            body = json.loads(request.content)
            assert body["name"] == "Demo User" and body["confirmPassword"] == "password1"
            return httpx.Response(200, json={"success": True, "data": {"user": {
                "id": "u1", "email": "demo@example.com", "name": "Demo User"}, "expiresIn": 86400}},
                headers={"set-cookie": "memorytrust_token=session.abc; Path=/"})
        if request.url.path.endswith("/auth/login"):
            return httpx.Response(200, json={"success": True, "data": {"user": {
                "id": "u1", "email": "demo@example.com", "name": "Demo User"}, "expiresIn": 86400}})
        if request.url.path == "/api/v1/memories":
            assert request.headers["cookie"] == "memorytrust_token=session.abc"
            return httpx.Response(200, json={"success": True, "data": {"data": [{**MEMORY,
                "id": "demo-memory", "createdAt": NOW + "Z", "updatedAt": NOW + "Z"}], "total": 1}})
        return httpx.Response(200, json={"success": True, "data": True})
    with MemoryTrust(api_base_url="http://demo", demo=True, calls_per_minute=1000000,
                     transport=httpx.MockTransport(handler)) as api:
        auth = api.register("Demo User", "demo@example.com", "password1")
        assert auth.user_id == "u1" and auth.username == "Demo User"
        assert api._client.cookies.get("memorytrust_token") == "session.abc"
        assert api.list_memories()[0].id == "demo-memory"
        api.logout()
        assert not api._client.cookies


def test_4xx_is_not_retried_and_timeout_uses_sdk_exception():
    count = 0
    def bad_request(request):
        nonlocal count
        count += 1
        return httpx.Response(400, json={"message": "bad fields"})
    with client(bad_request) as api:
        with pytest.raises(APIError) as error:
            api.get_memory(11)
        assert error.value.status_code == 400 and count == 1

    transport = httpx.MockTransport(lambda request: (_ for _ in ()).throw(httpx.ReadTimeout("late", request=request)))
    with MemoryTrust(base_url="http://core", workspace_id=7, max_retries=1,
                     calls_per_minute=1000000, transport=transport) as api:
        with pytest.raises(TimeoutError) as error:
            api.get_memory(11)
        assert error.value.timeout_seconds == 30.0


@pytest.mark.asyncio
async def test_async_client_performs_http_and_parses_spring_page():
    def handler(request):
        assert request.url.path == "/api/v1/memories/workspace/7"
        assert request.url.params["size"] == "5"
        return httpx.Response(200, json={"content": [MEMORY], "totalElements": 1})
    async with AsyncMemoryTrust(api_base_url="http://core", workspace_id=7, calls_per_minute=1000000,
                                transport=httpx.MockTransport(handler)) as api:
        memories = await api.list_memories(size=5)
        assert memories[0].agent_id == "agent-1"
