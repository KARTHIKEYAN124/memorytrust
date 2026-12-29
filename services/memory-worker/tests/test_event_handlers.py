"""Tests for event handlers."""

import pytest

from src.event_handlers import EventHandlers


@pytest.mark.asyncio
class TestMemoryCandidateReceived:
    """Tests for memory candidate received handler."""

    async def test_handle_memory_candidate_received(self, sample_memory_candidate_event):
        """Test processing memory candidate event."""
        handlers = EventHandlers()

        # Mock the dependencies
        result = await handlers.handle_memory_candidate_received(sample_memory_candidate_event)

        assert result is not None
        assert "external_id" in result
        assert "embedding" in result
        assert "classification" in result
        assert "validation" in result


@pytest.mark.asyncio
class TestMemoryCreated:
    """Tests for memory created handler."""

    async def test_handle_memory_created(self, sample_memory_created_event):
        """Test processing memory created event."""
        handlers = EventHandlers()

        result = await handlers.handle_memory_created(sample_memory_created_event)

        assert result is not None
        assert "memory_id" in result
        assert "indexed" in result
        assert "relationships_count" in result


@pytest.mark.asyncio
class TestMemoryConflictDetected:
    """Tests for memory conflict detected handler."""

    async def test_handle_memory_conflict_detected(self, sample_conflict_event):
        """Test processing memory conflict event."""
        handlers = EventHandlers()

        result = await handlers.handle_memory_conflict_detected(sample_conflict_event)

        assert result is not None
        assert "conflict_id" in result
        assert "severity" in result
        assert "analysis" in result
        assert "recommendation" in result
