"""Pytest configuration and fixtures."""

import asyncio
import os
from typing import AsyncGenerator

import pytest

# Set up test environment
os.environ["ENVIRONMENT"] = "test"
os.environ["DEBUG"] = "true"
os.environ["LOG_LEVEL"] = "DEBUG"


@pytest.fixture(scope="session")
def event_loop():
    """Create event loop for async tests."""
    loop = asyncio.get_event_loop_policy().new_event_loop()
    yield loop
    loop.close()


@pytest.fixture
async def mock_kafka_consumer():
    """Mock Kafka consumer."""
    class MockConsumer:
        def poll(self, timeout_ms=1000, max_records=100):
            return {}

        def commit(self):
            pass

        def close(self):
            pass

    return MockConsumer()


@pytest.fixture
async def mock_redis():
    """Mock Redis client."""
    class MockRedis:
        def __init__(self):
            self.data = {}

        async def get(self, key):
            return self.data.get(key)

        async def set(self, key, value):
            self.data[key] = value

        async def delete(self, key):
            if key in self.data:
                del self.data[key]

        async def ping(self):
            return True

        async def close(self):
            pass

    return MockRedis()


@pytest.fixture
def sample_memory_candidate_event() -> dict:
    """Sample memory candidate event."""
    return {
        "event_id": "evt-001",
        "external_id": "mem-ext-001",
        "workspace_id": 1,
        "agent_id": "agent-001",
        "content": "Sample memory content",
        "category": "GENERAL",
        "tags": {"important", "recent"},
        "metadata": {"source": "test"},
    }


@pytest.fixture
def sample_memory_created_event() -> dict:
    """Sample memory created event."""
    return {
        "event_id": "evt-002",
        "memory_id": 123,
        "external_id": "mem-ext-001",
        "workspace_id": 1,
        "content": "Sample memory content",
        "embedding": [0.1] * 1536,
        "trust_score": 0.8,
        "status": "ACTIVE",
    }


@pytest.fixture
def sample_conflict_event() -> dict:
    """Sample memory conflict event."""
    return {
        "event_id": "evt-003",
        "conflict_id": "conf-001",
        "memory_id": 123,
        "conflicting_memory_id": 124,
        "workspace_id": 1,
        "conflict_type": "SEMANTIC_CONTRADICTION",
        "similarity_score": 0.85,
        "details": {"reason": "Conflicting facts"},
    }
