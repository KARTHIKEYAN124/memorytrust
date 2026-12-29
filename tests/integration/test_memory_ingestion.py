"""
Integration tests for memory ingestion API.
Tests full workflow including database, cache, and message queue interactions.
"""

import asyncio
import json
import os
from datetime import datetime
from typing import Dict, Any

import pytest
import psycopg2
import redis
from kafka import KafkaProducer, KafkaConsumer
from pydantic import BaseModel, Field
import httpx


# Fixtures
@pytest.fixture(scope="session")
def postgres_connection():
    """Create PostgreSQL connection."""
    conn = psycopg2.connect(
        host=os.getenv("POSTGRES_HOST", "localhost"),
        port=int(os.getenv("POSTGRES_PORT", 5432)),
        database=os.getenv("POSTGRES_DB", "memorytrust_test"),
        user=os.getenv("POSTGRES_USER", "postgres"),
        password=os.getenv("POSTGRES_PASSWORD", "postgres"),
    )
    yield conn
    conn.close()


@pytest.fixture(scope="session")
def redis_client():
    """Create Redis client."""
    client = redis.Redis(
        host=os.getenv("REDIS_HOST", "localhost"),
        port=int(os.getenv("REDIS_PORT", 6379)),
        decode_responses=True,
    )
    client.ping()
    yield client
    client.close()


@pytest.fixture(scope="session")
def kafka_producer():
    """Create Kafka producer."""
    producer = KafkaProducer(
        bootstrap_servers=[os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092")],
        value_serializer=lambda v: json.dumps(v).encode("utf-8"),
    )
    yield producer
    producer.close()


@pytest.fixture(scope="session")
def api_client():
    """Create HTTP client for API."""
    base_url = os.getenv("API_URL", "http://localhost:8081/api")
    client = httpx.Client(
        base_url=base_url,
        headers={"Authorization": "Bearer test-token"},
        timeout=30.0,
    )
    yield client
    client.close()


@pytest.fixture(autouse=True)
def cleanup_database(postgres_connection):
    """Clean up database before each test."""
    cursor = postgres_connection.cursor()
    cursor.execute("TRUNCATE memories CASCADE")
    postgres_connection.commit()
    cursor.close()
    yield


# Models
class MemoryRequest(BaseModel):
    """Memory ingestion request model."""
    content: str
    source: str
    confidence: float = Field(ge=0.0, le=1.0)
    tags: list[str] = Field(default_factory=list)
    metadata: Dict[str, Any] = Field(default_factory=dict)


class MemoryResponse(BaseModel):
    """Memory response model."""
    id: str
    content: str
    source: str
    confidence: float
    status: str
    created_at: datetime
    version: int


# Tests
class TestMemoryIngestion:
    """Test memory ingestion functionality."""

    def test_basic_memory_ingestion(self, api_client):
        """Test basic memory ingestion."""
        memory_data = {
            "content": "The capital of France is Paris",
            "source": "knowledge_base",
            "confidence": 0.95,
            "tags": ["geography", "facts"],
        }

        response = api_client.post("/memories", json=memory_data)
        assert response.status_code == 201

        data = response.json()
        assert data["content"] == memory_data["content"]
        assert data["status"] == "ACTIVE"
        assert data["confidence"] == 0.95
        assert "id" in data

    def test_memory_retrieval(self, api_client):
        """Test memory retrieval by ID."""
        # Create memory
        memory_data = {
            "content": "Python is a programming language",
            "source": "documentation",
            "confidence": 0.98,
        }

        create_response = api_client.post("/memories", json=memory_data)
        memory_id = create_response.json()["id"]

        # Retrieve memory
        get_response = api_client.get(f"/memories/{memory_id}")
        assert get_response.status_code == 200

        data = get_response.json()
        assert data["id"] == memory_id
        assert data["content"] == memory_data["content"]

    def test_semantic_search(self, api_client):
        """Test semantic similarity search."""
        # Ingest multiple memories
        facts = [
            "The Earth orbits the Sun",
            "Mars is the red planet",
            "Venus has a thick atmosphere",
        ]

        for fact in facts:
            memory_data = {
                "content": fact,
                "source": "astronomy",
                "confidence": 0.99,
            }
            api_client.post("/memories", json=memory_data)

        # Search
        search_data = {
            "query": "What is the solar system?",
            "limit": 10,
            "threshold": 0.5,
        }

        response = api_client.post("/memories/search", json=search_data)
        assert response.status_code == 200

        data = response.json()
        assert len(data["results"]) >= 2
        assert all(result["content"] in facts for result in data["results"])

    def test_memory_versioning(self, api_client):
        """Test memory versioning and updates."""
        # Create initial memory
        memory_data = {
            "content": "Initial fact",
            "source": "source1",
            "confidence": 0.9,
        }

        create_response = api_client.post("/memories", json=memory_data)
        memory_id = create_response.json()["id"]

        # Update memory
        update_data = {
            "content": "Updated fact",
            "confidence": 0.95,
        }

        update_response = api_client.post(
            f"/memories/{memory_id}/update",
            json=update_data
        )
        assert update_response.status_code == 200

        data = update_response.json()
        assert data["version"] == 2
        assert data["content"] == "Updated fact"

        # Check history
        history_response = api_client.get(f"/memories/{memory_id}/history")
        assert history_response.status_code == 200

        history = history_response.json()
        assert len(history["versions"]) == 2

    def test_concurrent_ingestion(self, api_client):
        """Test concurrent memory ingestion."""
        import concurrent.futures

        def create_memory(index):
            memory_data = {
                "content": f"Concurrent memory {index}",
                "source": "concurrent-test",
                "confidence": 0.9,
            }
            response = api_client.post("/memories", json=memory_data)
            return response.status_code == 201

        with concurrent.futures.ThreadPoolExecutor(max_workers=10) as executor:
            futures = [executor.submit(create_memory, i) for i in range(10)]
            results = [f.result() for f in concurrent.futures.as_completed(futures)]

        assert all(results)
        assert len(results) == 10

    def test_invalid_confidence_score(self, api_client):
        """Test validation of confidence score."""
        memory_data = {
            "content": "Test fact",
            "source": "test",
            "confidence": 1.5,  # Invalid: > 1.0
        }

        response = api_client.post("/memories", json=memory_data)
        assert response.status_code == 422

    def test_missing_required_fields(self, api_client):
        """Test validation of required fields."""
        memory_data = {
            "source": "test",
            "confidence": 0.9,
            # Missing 'content'
        }

        response = api_client.post("/memories", json=memory_data)
        assert response.status_code == 422

    def test_memory_caching(self, api_client, redis_client):
        """Test that frequently accessed memories are cached."""
        # Create memory
        memory_data = {
            "content": "Cached memory",
            "source": "cache-test",
            "confidence": 0.9,
        }

        create_response = api_client.post("/memories", json=memory_data)
        memory_id = create_response.json()["id"]

        # Clear cache
        redis_client.flushdb()

        # First access (not cached)
        first_response = api_client.get(f"/memories/{memory_id}")
        assert first_response.status_code == 200

        # Check if cached
        cache_key = f"memory:{memory_id}"
        cached_data = redis_client.get(cache_key)
        assert cached_data is not None

        # Second access should be faster
        second_response = api_client.get(f"/memories/{memory_id}")
        assert second_response.status_code == 200
        assert second_response.json() == first_response.json()

    def test_database_persistence(self, api_client, postgres_connection):
        """Test that memories are persisted to database."""
        # Create memory
        memory_data = {
            "content": "Persisted memory",
            "source": "db-test",
            "confidence": 0.95,
        }

        create_response = api_client.post("/memories", json=memory_data)
        memory_id = create_response.json()["id"]

        # Query database directly
        cursor = postgres_connection.cursor()
        cursor.execute(
            "SELECT id, content, source FROM memories WHERE id = %s",
            (memory_id,)
        )
        row = cursor.fetchone()
        cursor.close()

        assert row is not None
        assert row[1] == memory_data["content"]
        assert row[2] == memory_data["source"]

    def test_memory_deletion(self, api_client):
        """Test memory deletion."""
        # Create memory
        memory_data = {
            "content": "To be deleted",
            "source": "delete-test",
            "confidence": 0.9,
        }

        create_response = api_client.post("/memories", json=memory_data)
        memory_id = create_response.json()["id"]

        # Delete memory
        delete_response = api_client.delete(f"/memories/{memory_id}")
        assert delete_response.status_code == 204

        # Verify it's deleted
        get_response = api_client.get(f"/memories/{memory_id}")
        assert get_response.status_code == 404

    def test_bulk_ingestion(self, api_client):
        """Test bulk memory ingestion."""
        memories = [
            {
                "content": f"Bulk memory {i}",
                "source": "bulk-test",
                "confidence": 0.9,
            }
            for i in range(100)
        ]

        bulk_data = {"memories": memories}

        response = api_client.post("/memories/bulk", json=bulk_data)
        assert response.status_code == 201

        data = response.json()
        assert data["created"] == 100
        assert len(data["memory_ids"]) == 100

    def test_memory_filtering(self, api_client):
        """Test memory filtering by source and tags."""
        # Create memories with different sources and tags
        api_client.post("/memories", json={
            "content": "Memory 1",
            "source": "source-a",
            "confidence": 0.9,
            "tags": ["tag1", "tag2"],
        })

        api_client.post("/memories", json={
            "content": "Memory 2",
            "source": "source-b",
            "confidence": 0.9,
            "tags": ["tag1", "tag3"],
        })

        api_client.post("/memories", json={
            "content": "Memory 3",
            "source": "source-a",
            "confidence": 0.9,
            "tags": ["tag2", "tag3"],
        })

        # Filter by source
        response = api_client.get("/memories?source=source-a")
        assert response.status_code == 200
        assert len(response.json()["results"]) == 2

        # Filter by tag
        response = api_client.get("/memories?tag=tag1")
        assert response.status_code == 200
        assert len(response.json()["results"]) == 2


class TestMemoryAuthorization:
    """Test authorization and access control."""

    def test_unauthorized_access(self):
        """Test that unauthorized access is rejected."""
        client = httpx.Client(base_url="http://localhost:8081/api")
        response = client.get("/memories")
        assert response.status_code == 401
        client.close()

    def test_tenant_isolation(self, api_client):
        """Test tenant data isolation."""
        # Create memory as tenant A
        memory_data = {
            "content": "Tenant A data",
            "source": "tenant-test",
            "confidence": 0.9,
        }

        api_client.headers["X-Tenant-ID"] = "tenant-a"
        create_response = api_client.post("/memories", json=memory_data)
        assert create_response.status_code == 201
        memory_id = create_response.json()["id"]

        # Try to access as tenant B
        api_client.headers["X-Tenant-ID"] = "tenant-b"
        get_response = api_client.get(f"/memories/{memory_id}")
        assert get_response.status_code == 403

    def test_read_only_token(self, api_client):
        """Test read-only access token."""
        # Create memory with admin token
        api_client.headers["Authorization"] = "Bearer admin-token"
        memory_data = {
            "content": "Protected memory",
            "source": "auth-test",
            "confidence": 0.9,
        }
        create_response = api_client.post("/memories", json=memory_data)
        memory_id = create_response.json()["id"]

        # Try to modify with read-only token
        api_client.headers["Authorization"] = "Bearer readonly-token"
        update_data = {"content": "Attempted update"}
        update_response = api_client.post(
            f"/memories/{memory_id}/update",
            json=update_data
        )
        assert update_response.status_code == 403


if __name__ == "__main__":
    pytest.main([__file__, "-v"])
