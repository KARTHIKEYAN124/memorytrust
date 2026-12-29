"""Tests for trust calculator."""

import pytest
from src.services.trust_calculator import TrustCalculator


class TestTrustCalculator:
    """Test cases for TrustCalculator."""

    def test_calculate_trust_score_all_high(self, trust_calculator):
        """Test trust score calculation with all high factors."""
        result = trust_calculator.calculate_trust_score(
            source_credibility=0.9,
            consistency=0.9,
            evidence_quality=0.9,
            temporal_recency=0.9,
            corroboration=0.9,
        )

        assert "overall_score" in result
        assert result["overall_score"] > 0.8
        assert result["risk_level"] == "low"

    def test_calculate_trust_score_all_low(self, trust_calculator):
        """Test trust score calculation with all low factors."""
        result = trust_calculator.calculate_trust_score(
            source_credibility=0.2,
            consistency=0.2,
            evidence_quality=0.2,
            temporal_recency=0.2,
            corroboration=0.2,
        )

        assert "overall_score" in result
        assert result["overall_score"] < 0.3
        assert result["risk_level"] in ["high", "critical"]

    def test_calculate_trust_score_mixed(self, trust_calculator):
        """Test trust score calculation with mixed factors."""
        result = trust_calculator.calculate_trust_score(
            source_credibility=0.8,
            consistency=0.6,
            evidence_quality=0.7,
            temporal_recency=0.5,
            corroboration=0.4,
        )

        assert 0 <= result["overall_score"] <= 1
        assert "risk_level" in result
        assert result["risk_level"] in ["low", "medium", "high", "critical"]

    def test_trust_score_normalization(self, trust_calculator):
        """Test that scores outside 0-1 range are normalized."""
        result = trust_calculator.calculate_trust_score(
            source_credibility=1.5,  # > 1.0
            consistency=-0.5,  # < 0
            evidence_quality=0.5,
            temporal_recency=0.5,
            corroboration=0.5,
        )

        assert 0 <= result["source_credibility_score"] <= 1
        assert 0 <= result["consistency_score"] <= 1
        assert result["source_credibility_score"] == 1.0
        assert result["consistency_score"] == 0.0

    def test_rank_memories_by_trust(self, trust_calculator):
        """Test ranking memories by trust score."""
        memories = [
            {
                "source_credibility": 0.5,
                "consistency": 0.5,
                "evidence_quality": 0.5,
                "temporal_recency": 0.5,
                "corroboration": 0.5,
            },
            {
                "source_credibility": 0.9,
                "consistency": 0.9,
                "evidence_quality": 0.9,
                "temporal_recency": 0.9,
                "corroboration": 0.9,
            },
            {
                "source_credibility": 0.2,
                "consistency": 0.2,
                "evidence_quality": 0.2,
                "temporal_recency": 0.2,
                "corroboration": 0.2,
            },
        ]

        ranked = trust_calculator.rank_memories_by_trust(memories)

        assert len(ranked) == 3
        assert ranked[0]["rank"] == 1
        assert ranked[1]["rank"] == 2
        assert ranked[2]["rank"] == 3
        # Highest score should be first
        assert ranked[0]["trust_score"] > ranked[1]["trust_score"]
        assert ranked[1]["trust_score"] > ranked[2]["trust_score"]

    def test_compare_trust_profiles(self, trust_calculator):
        """Test comparing two trust profiles."""
        profile1 = {
            "source_credibility": 0.8,
            "consistency": 0.8,
            "evidence_quality": 0.8,
            "temporal_recency": 0.8,
            "corroboration": 0.8,
        }

        profile2 = {
            "source_credibility": 0.3,
            "consistency": 0.3,
            "evidence_quality": 0.3,
            "temporal_recency": 0.3,
            "corroboration": 0.3,
        }

        comparison = trust_calculator.compare_trust_profiles(profile1, profile2)

        assert "profile1_score" in comparison
        assert "profile2_score" in comparison
        assert "overall_difference" in comparison
        assert "higher_trust_profile" in comparison
        assert comparison["profile1_score"] > comparison["profile2_score"]
        assert comparison["higher_trust_profile"] == 1

    def test_assess_contradiction_impact(self, trust_calculator):
        """Test assessing contradiction impact on trust."""
        result = trust_calculator.assess_contradiction_impact(
            primary_trust_score=0.8,
            contradiction_confidence=0.7,
            evidence_supporting_contradiction=3,
        )

        assert "original_trust_score" in result
        assert "updated_trust_score" in result
        assert "trust_reduction" in result
        assert result["updated_trust_score"] < result["original_trust_score"]
        assert result["trust_reduction"] > 0

    def test_risk_assessment_low(self, trust_calculator):
        """Test low risk assessment."""
        result = trust_calculator.calculate_trust_score(
            source_credibility=0.9,
            consistency=0.9,
            evidence_quality=0.9,
            temporal_recency=0.9,
            corroboration=0.8,
        )

        assert result["risk_level"] == "low"

    def test_risk_assessment_critical(self, trust_calculator):
        """Test critical risk assessment."""
        result = trust_calculator.calculate_trust_score(
            source_credibility=0.1,
            consistency=0.1,
            evidence_quality=0.1,
            temporal_recency=0.1,
            corroboration=0.1,
        )

        assert result["risk_level"] == "critical"

    def test_trustworthiness_assessment_generation(self, trust_calculator):
        """Test trustworthiness assessment text generation."""
        result = trust_calculator.calculate_trust_score(
            source_credibility=0.8,
            consistency=0.8,
            evidence_quality=0.8,
            temporal_recency=0.8,
            corroboration=0.8,
        )

        assert "trustworthiness_assessment" in result
        assert isinstance(result["trustworthiness_assessment"], str)
        assert len(result["trustworthiness_assessment"]) > 0

    def test_recommendations_generation(self, trust_calculator):
        """Test recommendations generation."""
        result = trust_calculator.calculate_trust_score(
            source_credibility=0.3,
            consistency=0.4,
            evidence_quality=0.2,
            temporal_recency=0.1,
            corroboration=0.2,
        )

        assert "recommendations" in result
        assert isinstance(result["recommendations"], list)
        assert len(result["recommendations"]) > 0
