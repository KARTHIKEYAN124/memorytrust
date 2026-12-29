"""Integration tests for provenance analysis and memory repair."""

from datetime import datetime, timedelta

import pytest


class TestProvenanceAnalyzer:
    """Test cases for ProvenanceAnalyzer."""

    def test_evaluate_provenance_no_records(self, provenance_analyzer):
        """Test provenance evaluation with no records."""
        result = provenance_analyzer.evaluate_provenance([])

        assert result["has_provenance"] is False
        assert result["source_confidence"] == 0.0
        assert result["credibility_score"] == 0.0

    def test_evaluate_provenance_single_source(self, provenance_analyzer):
        """Test provenance evaluation with single source."""
        provenance_records = [
            {
                "source_type": "direct_input",
                "confidence": 0.9,
                "source_agent_id": "agent-1",
            }
        ]

        result = provenance_analyzer.evaluate_provenance(provenance_records)

        assert result["has_provenance"] is True
        assert result["source_count"] == 1
        assert result["source_confidence"] > 0
        assert "evaluation" in result

    def test_evaluate_provenance_multiple_sources(self, provenance_analyzer):
        """Test provenance evaluation with multiple sources."""
        provenance_records = [
            {"source_type": "direct_input", "confidence": 0.9},
            {"source_type": "user_feedback", "confidence": 0.8},
            {"source_type": "corroboration", "confidence": 0.7},
        ]

        result = provenance_analyzer.evaluate_provenance(provenance_records)

        assert result["source_count"] == 3
        assert result["source_confidence"] > 0.7

    def test_analyze_source_credibility(self, provenance_analyzer):
        """Test source credibility analysis."""
        result = provenance_analyzer.analyze_source_credibility("agent-1")

        assert "source_agent_id" in result
        assert "base_credibility" in result
        assert "adjusted_credibility" in result
        assert 0 <= result["base_credibility"] <= 1
        assert 0 <= result["adjusted_credibility"] <= 1

    def test_analyze_source_credibility_with_history(self, provenance_analyzer):
        """Test source credibility with history."""
        history = [
            {"accurate": True},
            {"accurate": True},
            {"accurate": False},
            {"accurate": True},
        ]

        result = provenance_analyzer.analyze_source_credibility("agent-1", history)

        assert result["adjusted_credibility"] > result["base_credibility"]  # History helps
        assert result["confidence_in_assessment"] > 0.5

    def test_trace_provenance_chain(self, provenance_analyzer):
        """Test tracing provenance chain."""
        provenance = {
            "source_agent_id": "agent-1",
            "source_type": "direct_input",
            "confidence": 0.9,
            "created_at": datetime.utcnow().isoformat(),
        }

        result = provenance_analyzer.trace_provenance_chain(provenance, depth=3)

        assert "chain_length" in result
        assert "chain" in result
        assert isinstance(result["chain"], list)
        assert "chain_confidence" in result

    def test_evaluate_temporal_provenance_recent(self, provenance_analyzer):
        """Test temporal provenance for recent memory."""
        now = datetime.utcnow()
        created_at = now - timedelta(hours=1)
        updated_at = now - timedelta(minutes=10)

        result = provenance_analyzer.evaluate_temporal_provenance(created_at, updated_at)

        assert result["days_since_update"] == 0
        assert result["recency_score"] > 0.9
        assert result["validity_score"] == 1.0

    def test_evaluate_temporal_provenance_expired(self, provenance_analyzer):
        """Test temporal provenance for expired memory."""
        now = datetime.utcnow()
        created_at = now - timedelta(days=30)
        updated_at = now - timedelta(days=25)
        expires_at = now - timedelta(days=5)

        result = provenance_analyzer.evaluate_temporal_provenance(created_at, updated_at, expires_at)

        assert result["days_until_expiry"] < 0
        assert result["validity_score"] == 0.0
        assert result["temporal_credibility"] == 0.0

    def test_evaluate_temporal_provenance_with_expiry(self, provenance_analyzer):
        """Test temporal provenance with future expiry."""
        now = datetime.utcnow()
        created_at = now - timedelta(days=5)
        updated_at = now - timedelta(days=1)
        expires_at = now + timedelta(days=30)

        result = provenance_analyzer.evaluate_temporal_provenance(created_at, updated_at, expires_at)

        assert result["validity_score"] == 1.0
        assert result["temporal_credibility"] > 0.9

    def test_evaluate_corroboration_no_support(self, provenance_analyzer):
        """Test corroboration with no supporting evidence."""
        result = provenance_analyzer.evaluate_corroboration({}, [], [])

        assert result["corroboration_count"] == 0
        assert result["corroboration_score"] == 0.0
        assert result["is_corroborated"] is False

    def test_evaluate_corroboration_strong_support(self, provenance_analyzer):
        """Test corroboration with strong support."""
        primary = {"content": "Event happened"}
        supporting = [{"content": "Event occurred"}, {"content": "Event took place"}]
        similarities = [0.8, 0.85]

        result = provenance_analyzer.evaluate_corroboration(primary, supporting, similarities)

        assert result["corroboration_count"] == 2
        assert result["strong_support_count"] == 2
        assert result["is_corroborated"] is True
        assert result["corroboration_score"] > 0.8

    def test_evaluate_corroboration_mixed_support(self, provenance_analyzer):
        """Test corroboration with mixed support."""
        primary = {}
        supporting = [
            {},  # Strong support
            {},  # Moderate support
            {},  # Weak support
        ]
        similarities = [0.75, 0.6, 0.3]

        result = provenance_analyzer.evaluate_corroboration(primary, supporting, similarities)

        assert result["strong_support_count"] == 1
        assert result["moderate_support_count"] == 1
        assert result["weak_support_count"] == 1


class TestMemoryRepairEngine:
    """Test cases for MemoryRepairEngine."""

    def test_propose_repair_no_evidence(self, memory_repair_engine):
        """Test repair proposal with no evidence."""
        result = memory_repair_engine.propose_repair("Original content", [])

        assert result["repair_proposed"] is False

    def test_propose_merge_repair(self, memory_repair_engine):
        """Test merge repair proposal."""
        original = "The event happened on Monday"
        evidence = [
            "The event occurred on Monday morning",
            "Monday's event was successful",
        ]

        result = memory_repair_engine.propose_repair(
            original, evidence, repair_type="merge"
        )

        assert "repair_proposed" in result
        assert "repaired_content" in result
        assert "confidence_score" in result
        assert result["repair_type"] == "merge"

    def test_propose_update_repair(self, memory_repair_engine):
        """Test update repair proposal."""
        original = "The meeting was at 2 PM"
        evidence = ["The meeting was at 3 PM"]

        result = memory_repair_engine.propose_repair(
            original, evidence, repair_type="update"
        )

        assert result["repair_type"] == "update"
        assert result["repair_proposed"]

    def test_propose_deduplicate_repair(self, memory_repair_engine):
        """Test deduplication repair."""
        original = "The event succeeded"
        evidence = ["The event succeeded", "The event was successful"]

        result = memory_repair_engine.propose_repair(
            original, evidence, repair_type="deduplicate"
        )

        assert result["repair_type"] == "deduplicate"
        if result["repair_proposed"]:
            assert "analysis" in result

    def test_propose_contradiction_resolution(self, memory_repair_engine):
        """Test contradiction resolution repair."""
        original = "The meeting was productive"
        evidence = ["The meeting was unproductive", "The meeting failed"]

        result = memory_repair_engine.propose_repair(
            original, evidence, repair_type="resolve_contradiction"
        )

        assert result["repair_type"] == "resolve_contradiction"
        if result["repair_proposed"]:
            assert "analysis" in result

    def test_normalize_scores(self):
        """Test score normalization."""
        from src.services.memory_repair_engine import MemoryRepairEngine

        scores = [0.1, 0.5, 0.9]
        normalized = MemoryRepairEngine._normalize_scores(scores)

        assert len(normalized) == 3
        assert min(normalized) == 0.0
        assert max(normalized) == 1.0

    def test_evaluate_repair(self, memory_repair_engine):
        """Test repair evaluation."""
        original = "Event on Monday"
        repaired = "Event on Tuesday"
        validation_evidence = ["Event occurred on Tuesday"]

        result = memory_repair_engine.evaluate_repair(original, repaired, validation_evidence)

        assert "avg_validation_similarity" in result
        assert "modification_degree" in result
        assert "repair_quality_score" in result
        assert 0 <= result["repair_quality_score"] <= 1

    def test_evaluate_repair_no_validation(self, memory_repair_engine):
        """Test repair evaluation with no validation evidence."""
        original = "Event on Monday"
        repaired = "Event on Tuesday"

        result = memory_repair_engine.evaluate_repair(original, repaired, [])

        assert result["avg_validation_similarity"] == 0
        assert "repair_quality_score" in result


class TestRepairAndProvenanceIntegration:
    """Integration tests for repair and provenance together."""

    def test_repair_with_provenance_tracking(self, memory_repair_engine, provenance_analyzer):
        """Test repair process with provenance considerations."""
        # Original memory with provenance
        original = "Agent reported success on Monday"
        provenance_records = [
            {"source_type": "agent_inference", "confidence": 0.6}
        ]

        # Evaluate provenance
        provenance_eval = provenance_analyzer.evaluate_provenance(provenance_records)
        assert provenance_eval["source_confidence"] > 0

        # Evidence from better sources
        evidence = ["User confirmed success on Tuesday morning"]
        evidence_scores = [0.9]  # Higher credibility

        # Propose repair
        repair = memory_repair_engine.propose_repair(
            original, evidence, evidence_scores, "update"
        )

        if repair["repair_proposed"]:
            # Evaluate repair
            evaluation = memory_repair_engine.evaluate_repair(
                original, repair["repaired_content"], evidence
            )
            assert evaluation["repair_quality_score"] > 0
