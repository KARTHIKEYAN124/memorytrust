"""Multi-factor trust scoring service."""

import logging
from typing import Optional

from src.config import settings
from src.logger import get_correlation_id

logger = logging.getLogger(__name__)


class TrustCalculator:
    """Service for computing trust scores using multiple factors."""

    def __init__(self):
        """Initialize trust calculator with configured weights."""
        self.weights = settings.trust_score_weights
        # Normalize weights to sum to 1.0
        total = sum(self.weights.values())
        self.weights = {k: v / total for k, v in self.weights.items()}

    def calculate_trust_score(
        self,
        source_credibility: float,
        consistency: float,
        evidence_quality: float,
        temporal_recency: float,
        corroboration: float,
        additional_factors: Optional[dict[str, float]] = None,
    ) -> dict:
        """
        Calculate overall trust score from multiple factors.

        Args:
            source_credibility: Score (0-1) for source reliability
            consistency: Score (0-1) for internal consistency
            evidence_quality: Score (0-1) for evidence quality
            temporal_recency: Score (0-1) for how recent the information is
            corroboration: Score (0-1) for corroboration by other sources
            additional_factors: Optional additional weighted factors

        Returns:
            Comprehensive trust score analysis
        """
        try:
            # Normalize all inputs to 0-1 range
            source_credibility = max(0, min(1, source_credibility))
            consistency = max(0, min(1, consistency))
            evidence_quality = max(0, min(1, evidence_quality))
            temporal_recency = max(0, min(1, temporal_recency))
            corroboration = max(0, min(1, corroboration))

            # Compute weighted score
            overall_score = (
                self.weights["source_credibility"] * source_credibility
                + self.weights["consistency"] * consistency
                + self.weights["evidence_quality"] * evidence_quality
                + self.weights["temporal_recency"] * temporal_recency
                + self.weights["corroboration"] * corroboration
            )

            # Apply additional factors if provided
            additional_score = 0
            additional_weights = {}
            if additional_factors:
                for factor_name, factor_score in additional_factors.items():
                    factor_score = max(0, min(1, factor_score))
                    weight = 0.1 / len(additional_factors)  # Allocate 10% to additional factors
                    additional_weights[factor_name] = weight
                    additional_score += weight * factor_score

                overall_score = overall_score * 0.9 + additional_score

            # Risk assessment
            risk_level = self._assess_risk(
                source_credibility, consistency, evidence_quality, temporal_recency, corroboration
            )

            return {
                "overall_score": float(overall_score),
                "source_credibility_score": float(source_credibility),
                "consistency_score": float(consistency),
                "evidence_quality_score": float(evidence_quality),
                "temporal_recency_score": float(temporal_recency),
                "corroboration_score": float(corroboration),
                "additional_factors": additional_factors or {},
                "weights": self.weights,
                "risk_level": risk_level,
                "trustworthiness_assessment": self._generate_assessment(overall_score, risk_level),
                "recommendations": self._generate_recommendations(
                    source_credibility, consistency, evidence_quality, temporal_recency, corroboration
                ),
            }
        except Exception as e:
            logger.error(
                f"Error calculating trust score: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def rank_memories_by_trust(self, memories: list[dict]) -> list[dict]:
        """
        Rank a list of memories by trust score.

        Each memory dict should contain trust score factors.

        Args:
            memories: List of memory dicts with trust factors

        Returns:
            Sorted list with ranking
        """
        try:
            ranked = []

            for idx, memory in enumerate(memories):
                score_result = self.calculate_trust_score(
                    source_credibility=memory.get("source_credibility", 0.5),
                    consistency=memory.get("consistency", 0.5),
                    evidence_quality=memory.get("evidence_quality", 0.5),
                    temporal_recency=memory.get("temporal_recency", 0.5),
                    corroboration=memory.get("corroboration", 0.5),
                )

                ranked.append(
                    {
                        "rank": 0,  # Will be assigned after sorting
                        "memory_index": idx,
                        "trust_score": score_result["overall_score"],
                        "memory": memory,
                        "assessment": score_result,
                    }
                )

            # Sort by trust score (highest first)
            ranked.sort(key=lambda x: x["trust_score"], reverse=True)

            # Assign ranks
            for rank, item in enumerate(ranked, 1):
                item["rank"] = rank

            return ranked
        except Exception as e:
            logger.error(
                f"Error ranking memories by trust: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def compare_trust_profiles(self, profile1: dict, profile2: dict) -> dict:
        """
        Compare trust profiles of two memories.

        Args:
            profile1: First trust profile
            profile2: Second trust profile

        Returns:
            Comparison analysis
        """
        try:
            score1 = self.calculate_trust_score(
                source_credibility=profile1.get("source_credibility", 0.5),
                consistency=profile1.get("consistency", 0.5),
                evidence_quality=profile1.get("evidence_quality", 0.5),
                temporal_recency=profile1.get("temporal_recency", 0.5),
                corroboration=profile1.get("corroboration", 0.5),
            )

            score2 = self.calculate_trust_score(
                source_credibility=profile2.get("source_credibility", 0.5),
                consistency=profile2.get("consistency", 0.5),
                evidence_quality=profile2.get("evidence_quality", 0.5),
                temporal_recency=profile2.get("temporal_recency", 0.5),
                corroboration=profile2.get("corroboration", 0.5),
            )

            overall_diff = score1["overall_score"] - score2["overall_score"]

            factor_diffs = {
                "source_credibility": score1["source_credibility_score"] - score2["source_credibility_score"],
                "consistency": score1["consistency_score"] - score2["consistency_score"],
                "evidence_quality": score1["evidence_quality_score"] - score2["evidence_quality_score"],
                "temporal_recency": score1["temporal_recency_score"] - score2["temporal_recency_score"],
                "corroboration": score1["corroboration_score"] - score2["corroboration_score"],
            }

            # Identify key differences
            key_differences = {
                name: diff for name, diff in factor_diffs.items() if abs(diff) > 0.2
            }

            recommendation = self._generate_comparison_recommendation(overall_diff, key_differences)

            return {
                "profile1_score": score1["overall_score"],
                "profile2_score": score2["overall_score"],
                "overall_difference": overall_diff,
                "higher_trust_profile": 1 if overall_diff > 0 else (2 if overall_diff < 0 else 0),
                "confidence_in_comparison": abs(overall_diff),
                "factor_differences": factor_diffs,
                "key_differences": key_differences,
                "recommendation": recommendation,
                "profile1_assessment": score1["trustworthiness_assessment"],
                "profile2_assessment": score2["trustworthiness_assessment"],
            }
        except Exception as e:
            logger.error(
                f"Error comparing trust profiles: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def assess_contradiction_impact(
        self,
        primary_trust_score: float,
        contradiction_confidence: float,
        evidence_supporting_contradiction: int,
    ) -> dict:
        """
        Assess the impact of a detected contradiction on trust.

        Args:
            primary_trust_score: Current trust score of primary memory
            contradiction_confidence: Confidence of contradiction detection
            evidence_supporting_contradiction: Number of contradicting memories

        Returns:
            Impact assessment with updated trust scores
        """
        try:
            # Calculate trust reduction based on contradiction strength
            contradiction_strength = contradiction_confidence * min(evidence_supporting_contradiction / 5, 1.0)

            updated_trust = primary_trust_score * (1 - contradiction_strength * 0.5)
            trust_reduction = primary_trust_score - updated_trust

            return {
                "original_trust_score": primary_trust_score,
                "updated_trust_score": updated_trust,
                "trust_reduction": trust_reduction,
                "contradiction_strength": contradiction_strength,
                "recommendation": self._generate_contradiction_recommendation(
                    updated_trust, contradiction_strength
                ),
                "suggested_actions": self._suggest_actions_for_contradiction(updated_trust),
            }
        except Exception as e:
            logger.error(
                f"Error assessing contradiction impact: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def _assess_risk(
        self,
        source_credibility: float,
        consistency: float,
        evidence_quality: float,
        temporal_recency: float,
        corroboration: float,
    ) -> str:
        """Assess risk level based on factors."""
        avg_score = (source_credibility + consistency + evidence_quality + temporal_recency + corroboration) / 5

        min_score = min(source_credibility, consistency, evidence_quality, temporal_recency, corroboration)

        if avg_score > 0.8 and min_score > 0.6:
            return "low"
        elif avg_score > 0.6 and min_score > 0.3:
            return "medium"
        elif avg_score > 0.4:
            return "high"
        else:
            return "critical"

    def _generate_assessment(self, overall_score: float, risk_level: str) -> str:
        """Generate human-readable trustworthiness assessment."""
        if overall_score > 0.85 and risk_level == "low":
            return "Highly trustworthy - memory should be treated as reliable"
        elif overall_score > 0.7:
            return "Moderately trustworthy - memory is likely accurate"
        elif overall_score > 0.5:
            return "Questionable trustworthiness - recommend caution"
        else:
            return "Low trustworthiness - memory should be verified or rejected"

    def _generate_recommendations(
        self,
        source_credibility: float,
        consistency: float,
        evidence_quality: float,
        temporal_recency: float,
        corroboration: float,
    ) -> list[str]:
        """Generate actionable recommendations based on factors."""
        recommendations = []

        if source_credibility < 0.5:
            recommendations.append("Verify source credibility or find alternative sources")

        if consistency < 0.6:
            recommendations.append("Memory shows inconsistencies - review for contradictions")

        if evidence_quality < 0.5:
            recommendations.append("Evidence quality is low - seek stronger supporting evidence")

        if temporal_recency < 0.4:
            recommendations.append("Information is outdated - look for more recent data")

        if corroboration < 0.3:
            recommendations.append("Memory lacks corroboration - seek supporting evidence from other sources")

        if not recommendations:
            recommendations.append("Memory trust factors are acceptable")

        return recommendations

    def _generate_comparison_recommendation(
        self, overall_difference: float, key_differences: dict[str, float]
    ) -> str:
        """Generate an actionable comparison of two trust profiles."""
        if overall_difference == 0:
            return "Profiles have equal trust; review additional provenance before deciding"

        higher_profile = 1 if overall_difference > 0 else 2
        recommendation = f"Prefer profile {higher_profile} based on its higher overall trust score"
        if key_differences:
            factors = ", ".join(sorted(key_differences))
            recommendation += f"; verify the differing factors: {factors}"
        return recommendation

    def _generate_contradiction_recommendation(self, updated_trust: float, contradiction_strength: float) -> str:
        """Generate recommendation in response to contradiction."""
        if updated_trust < 0.3:
            return "Contradiction is severe - consider repair or deletion"
        elif updated_trust < 0.5:
            return "Significant contradiction detected - initiate repair process"
        else:
            return "Minor contradiction detected - monitor and validate"

    def _suggest_actions_for_contradiction(self, updated_trust: float) -> list[str]:
        """Suggest actions based on updated trust score after contradiction."""
        actions = []

        if updated_trust < 0.2:
            actions.append("Quarantine memory - prevent use in agent reasoning")
            actions.append("Initiate repair process with available evidence")
            actions.append("Flag for manual review")

        elif updated_trust < 0.5:
            actions.append("Mark as disputed - add contradiction metadata")
            actions.append("Propose memory repair using contradicting evidence")
            actions.append("Reduce weight in trust calculations")

        else:
            actions.append("Add contradiction metadata")
            actions.append("Continue monitoring for additional contradictions")
            actions.append("Consider soft update rather than replacement")

        return actions
