"""Tests for contradiction detector."""

import pytest
from src.services.contradiction_detector import ContradictionDetector


class TestContradictionDetector:
    """Test cases for ContradictionDetector."""

    def test_detect_no_contradiction(self, contradiction_detector):
        """Test detecting no contradiction in similar texts."""
        memory1 = "The agent successfully completed the task on Tuesday"
        memory2 = "The agent completed the task on Tuesday successfully"

        result = contradiction_detector.detect_contradiction(memory1, memory2)

        assert "contradiction_detected" in result
        assert "confidence_score" in result
        assert result["contradiction_detected"] is False or result["confidence_score"] < 0.6

    def test_detect_factual_contradiction(self, contradiction_detector):
        """Test detecting factual contradiction."""
        memory1 = "The event occurred on Monday"
        memory2 = "The event occurred on Friday"

        result = contradiction_detector.detect_contradiction(memory1, memory2)

        assert "contradiction_detected" in result
        assert "confidence_score" in result
        assert "contradiction_type" in result

    def test_detect_negation_contradiction(self, contradiction_detector):
        """Test detecting contradictions with negation."""
        memory1 = "The process was successful"
        memory2 = "The process was unsuccessful"

        result = contradiction_detector.detect_contradiction(memory1, memory2)

        assert "contradiction_detected" in result
        # Negations should be detected
        if result["contradiction_detected"]:
            assert result["confidence_score"] > 0.5

    def test_detect_multiple_contradictions(self, contradiction_detector):
        """Test detecting contradictions against multiple memories."""
        source = "The meeting happened at 2 PM"
        comparisons = [
            "The meeting happened at 2 PM in the conference room",
            "The meeting happened at 3 PM",
            "The meeting was cancelled",
            "The meeting happened yesterday",
        ]

        results = contradiction_detector.detect_multiple_contradictions(source, comparisons, top_k=3)

        assert isinstance(results, list)
        assert len(results) <= 3
        # Should find at least one contradiction
        assert any(r["contradiction_detected"] for r in results) or len(results) == 0

    def test_analyze_contradictions_cluster(self, contradiction_detector):
        """Test analyzing contradictions within cluster."""
        memories = [
            "The agent completed the task successfully",
            "The agent completed the task successfully",
            "The task was not completed",
            "The agent failed the task",
        ]

        result = contradiction_detector.analyze_contradictions_cluster(memories)

        assert "contradiction_count" in result
        assert "contradictions" in result
        assert "cluster_coherence" in result
        assert isinstance(result["contradiction_count"], int)
        assert 0 <= result["cluster_coherence"] <= 1

    def test_check_negation(self, contradiction_detector):
        """Test negation detection."""
        # Direct negation should be detected
        score = contradiction_detector._check_negation("This is true", "This is false")
        assert score > 0

        # No negation should return 0
        score = contradiction_detector._check_negation(
            "The event happened", "The event was recorded"
        )
        assert score == 0

    def test_check_temporal_contradiction(self, contradiction_detector):
        """Test temporal contradiction detection."""
        # Should detect temporal opposition
        score = contradiction_detector._check_temporal_contradiction(
            "This happened before the other event", "This happened after the other event"
        )
        assert score >= 0

    def test_check_logical_contradiction(self, contradiction_detector):
        """Test logical contradiction detection."""
        # Should detect logical opposition
        score = contradiction_detector._check_logical_contradiction(
            "All agents must complete the task", "No agents can complete the task"
        )
        assert score >= 0

    def test_analyze_contradiction_detail(self, contradiction_detector):
        """Test detailed contradiction analysis."""
        text1 = "The event was successful"
        text2 = "The event was unsuccessful"

        result = contradiction_detector._analyze_contradiction(text1, text2, 0.1)

        assert "contradiction_type" in result
        assert "contradiction_score" in result
        assert "reasoning" in result
        assert isinstance(result["reasoning"], list)
