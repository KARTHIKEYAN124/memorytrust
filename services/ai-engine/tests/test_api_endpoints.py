"""Integration tests for API endpoints."""

import pytest
from fastapi.testclient import TestClient


class TestAPIEndpoints:
    """Test cases for API endpoints."""

    def test_health_check(self, client):
        """Test health check endpoint."""
        response = client.get("/api/v1/health")

        assert response.status_code == 200
        data = response.json()
        assert data["status"] == "healthy"
        assert "timestamp" in data
        assert "service" in data

    def test_extract_memories(self, client):
        """Test memory extraction endpoint."""
        payload = {
            "content": "The agent completed the task successfully on Monday",
            "agent_id": "agent-1",
            "source": "direct_input",
            "metadata": {"context": "testing"},
        }

        response = client.post("/api/v1/extract", json=payload)

        assert response.status_code == 200
        data = response.json()
        assert "extracted_memories" in data
        assert len(data["extracted_memories"]) > 0
        assert "processing_time_ms" in data

    def test_extract_memories_missing_fields(self, client):
        """Test memory extraction with missing required fields."""
        payload = {
            "content": "Some content",
            # Missing agent_id and source
        }

        response = client.post("/api/v1/extract", json=payload)

        assert response.status_code == 422  # Validation error

    def test_analyze_memories(self, client):
        """Test memory analysis endpoint."""
        # First extract a memory
        extract_payload = {
            "content": "The event occurred successfully",
            "agent_id": "agent-1",
            "source": "test",
        }

        extract_response = client.post("/api/v1/extract", json=extract_payload)
        memory_id = extract_response.json()["extracted_memories"][0]["id"]

        # Then analyze it
        analyze_payload = {
            "memory_ids": [memory_id],
            "agent_id": "agent-1",
            "include_contradictions": True,
            "include_trust_scores": True,
        }

        response = client.post("/api/v1/analyze", json=analyze_payload)

        assert response.status_code == 200
        data = response.json()
        assert "memories" in data
        assert "contradictions" in data
        assert "trust_scores" in data
        assert "analysis_summary" in data

    def test_analyze_memories_not_found(self, client):
        """Test memory analysis with non-existent memory."""
        payload = {
            "memory_ids": ["nonexistent-id"],
            "agent_id": "agent-1",
        }

        response = client.post("/api/v1/analyze", json=payload)

        assert response.status_code == 404

    def test_detect_contradictions(self, client):
        """Test contradiction detection endpoint."""
        # Extract memories
        payload1 = {
            "content": "The meeting was on Monday at 2 PM",
            "agent_id": "agent-1",
            "source": "test",
        }

        payload2 = {
            "content": "The meeting was on Tuesday at 3 PM",
            "agent_id": "agent-1",
            "source": "test",
        }

        response1 = client.post("/api/v1/extract", json=payload1)
        memory1_id = response1.json()["extracted_memories"][0]["id"]

        response2 = client.post("/api/v1/extract", json=payload2)

        # Detect contradictions
        detect_payload = {
            "memory_id": memory1_id,
            "comparison_pool_size": 10,
        }

        response = client.post("/api/v1/detect-contradictions", json=detect_payload)

        assert response.status_code == 200
        data = response.json()
        assert "source_memory" in data
        assert "contradictions_found" in data
        assert "total_comparison_count" in data

    def test_detect_contradictions_not_found(self, client):
        """Test contradiction detection with non-existent memory."""
        payload = {
            "memory_id": "nonexistent-id",
            "comparison_pool_size": 10,
        }

        response = client.post("/api/v1/detect-contradictions", json=payload)

        assert response.status_code == 404

    def test_repair_memory(self, client):
        """Test memory repair endpoint."""
        # Extract a memory
        extract_payload = {
            "content": "The event happened on Monday",
            "agent_id": "agent-1",
            "source": "test",
        }

        extract_response = client.post("/api/v1/extract", json=extract_payload)
        memory_id = extract_response.json()["extracted_memories"][0]["id"]

        # Repair with manual fix
        repair_payload = {
            "memory_id": memory_id,
            "repair_type": "update",
            "manual_fix": "The event happened on Tuesday",
            "reasoning": "Corrected date",
        }

        response = client.post("/api/v1/repair", json=repair_payload)

        assert response.status_code == 200
        data = response.json()
        assert "repair_id" in data
        assert data["memory_id"] == memory_id
        assert data["proposed_repair"] == "The event happened on Tuesday"

    def test_repair_memory_not_found(self, client):
        """Test repair with non-existent memory."""
        payload = {
            "memory_id": "nonexistent-id",
            "repair_type": "update",
            "manual_fix": "Fixed content",
        }

        response = client.post("/api/v1/repair", json=payload)

        assert response.status_code == 404

    def test_get_memory(self, client):
        """Test retrieving a specific memory."""
        # Extract memory
        extract_payload = {
            "content": "Test memory content",
            "agent_id": "agent-1",
            "source": "test",
        }

        extract_response = client.post("/api/v1/extract", json=extract_payload)
        memory_id = extract_response.json()["extracted_memories"][0]["id"]

        # Retrieve it
        response = client.get(f"/api/v1/memories/{memory_id}")

        assert response.status_code == 200
        data = response.json()
        assert data["id"] == memory_id
        assert data["content"] == "Test memory content"

    def test_get_memory_not_found(self, client):
        """Test retrieving non-existent memory."""
        response = client.get("/api/v1/memories/nonexistent-id")

        assert response.status_code == 404

    def test_get_trust_score(self, client):
        """Test retrieving trust score."""
        # Extract memory (which creates a trust score)
        extract_payload = {
            "content": "Test memory",
            "agent_id": "agent-1",
            "source": "test",
        }

        extract_response = client.post("/api/v1/extract", json=extract_payload)
        memory_id = extract_response.json()["extracted_memories"][0]["id"]

        # Retrieve trust score
        response = client.get(f"/api/v1/trust/{memory_id}")

        assert response.status_code == 200
        data = response.json()
        assert "overall_score" in data
        assert "source_credibility_score" in data
        assert 0 <= data["overall_score"] <= 1

    def test_correlation_id_header(self, client):
        """Test that correlation ID is preserved in responses."""
        correlation_id = "test-correlation-123"
        headers = {"X-Correlation-ID": correlation_id}

        response = client.get("/api/v1/health", headers=headers)

        assert response.status_code == 200
        assert response.headers.get("X-Correlation-ID") == correlation_id

    def test_error_response_format(self, client):
        """Test that error responses have correct format."""
        response = client.get("/api/v1/memories/nonexistent")

        assert response.status_code == 404
        # Error response should include correlation ID
        assert "X-Correlation-ID" in response.headers
