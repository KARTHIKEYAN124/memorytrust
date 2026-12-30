"""Provenance analyzer for tracking and evaluating memory sources."""

import logging
from datetime import datetime, timedelta
from typing import Optional

from src.logger import get_correlation_id

logger = logging.getLogger(__name__)


class ProvenanceAnalyzer:
    """Service for analyzing and evaluating provenance of memories."""

    def __init__(self):
        """Initialize provenance analyzer."""
        self.source_credibility_weights = {
            "direct_input": 0.9,
            "agent_inference": 0.6,
            "corroboration": 0.7,
            "indirect_inference": 0.4,
            "user_feedback": 0.8,
            "external_source": 0.5,
        }

    def evaluate_provenance(self, provenance_records: list[dict]) -> dict:
        """
        Evaluate overall provenance quality of a memory.

        Args:
            provenance_records: List of provenance records with source info

        Returns:
            Evaluation metrics for memory provenance
        """
        try:
            if not provenance_records:
                return {
                    "has_provenance": False,
                    "source_confidence": 0.0,
                    "credibility_score": 0.0,
                    "evaluation": "No provenance information available",
                }

            # Compute weighted average confidence
            total_weight = 0
            weighted_confidence = 0

            for record in provenance_records:
                source_type = record.get("source_type", "unknown")
                weight = self.source_credibility_weights.get(source_type, 0.5)
                confidence = record.get("confidence", 0.5)

                weighted_confidence += weight * confidence
                total_weight += weight

            avg_confidence = weighted_confidence / total_weight if total_weight > 0 else 0

            return {
                "has_provenance": True,
                "source_count": len(provenance_records),
                "source_types": [r.get("source_type") for r in provenance_records],
                "source_confidence": float(avg_confidence),
                "credibility_score": self._compute_credibility_score(provenance_records),
                "evaluation": self._generate_provenance_evaluation(provenance_records, avg_confidence),
            }
        except Exception as e:
            logger.error(
                f"Error evaluating provenance: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def analyze_source_credibility(self, source_agent_id: str, source_history: Optional[list[dict]] = None) -> dict:
        """
        Analyze credibility of a source agent.

        Args:
            source_agent_id: ID of source agent
            source_history: Optional history of previous memories from this agent

        Returns:
            Credibility assessment
        """
        try:
            # Base credibility from source type
            base_credibility = self._assess_base_credibility(source_agent_id)

            # Adjust based on history if available
            if source_history:
                historical_score = self._compute_historical_credibility(source_history)
                adjusted_credibility = base_credibility * 0.6 + historical_score * 0.4
            else:
                adjusted_credibility = base_credibility

            return {
                "source_agent_id": source_agent_id,
                "base_credibility": base_credibility,
                "adjusted_credibility": adjusted_credibility,
                "assessment_date": datetime.utcnow().isoformat(),
                "confidence_in_assessment": self._get_assessment_confidence(source_history),
            }
        except Exception as e:
            logger.error(
                f"Error analyzing source credibility: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def trace_provenance_chain(self, memory_provenance: dict, depth: int = 3) -> dict:
        """
        Trace the provenance chain of a memory back through its sources.

        Args:
            memory_provenance: Provenance information for a memory
            depth: Maximum depth to trace

        Returns:
            Provenance chain analysis
        """
        try:
            chain = []
            current = memory_provenance
            current_depth = 0

            while current and current_depth < depth:
                chain.append(
                    {
                        "level": current_depth,
                        "source_agent": current.get("source_agent_id"),
                        "source_type": current.get("source_type"),
                        "confidence": current.get("confidence", 0.5),
                        "timestamp": current.get("created_at"),
                    }
                )

                # In a real system, we'd look up the source memory's provenance
                # For now, we just analyze the current level
                current = current.get("parent_provenance")
                current_depth += 1

            return {
                "chain_length": len(chain),
                "max_depth": current_depth,
                "chain": chain,
                "chain_confidence": self._compute_chain_confidence(chain),
                "analysis": self._generate_chain_analysis(chain),
            }
        except Exception as e:
            logger.error(
                f"Error tracing provenance chain: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def evaluate_temporal_provenance(
        self, created_at: datetime, updated_at: datetime, expires_at: Optional[datetime] = None
    ) -> dict:
        """
        Evaluate temporal aspects of provenance.

        Args:
            created_at: When memory was created
            updated_at: When memory was last updated
            expires_at: When memory expires (if applicable)

        Returns:
            Temporal provenance analysis
        """
        try:
            now = datetime.utcnow()

            # Age calculations
            age_days = (now - created_at).days if created_at else 0
            days_since_update = (now - updated_at).days if updated_at else 0

            # Recency score (more recent = higher score)
            if days_since_update == 0:
                recency_score = 1.0
            elif days_since_update < 7:
                recency_score = 0.95
            elif days_since_update < 30:
                recency_score = 0.7
            elif days_since_update < 90:
                recency_score = 0.5
            else:
                recency_score = max(0.1, 1.0 - days_since_update / 365)

            # Validity period score
            if expires_at:
                days_until_expiry = (expires_at - now).days
                if days_until_expiry < 0:
                    validity_score = 0.0
                elif days_until_expiry == 0:
                    validity_score = 0.3
                elif days_until_expiry < 7:
                    validity_score = 0.5
                else:
                    validity_score = 1.0
            else:
                validity_score = 1.0  # No expiry = indefinite validity

            return {
                "age_days": age_days,
                "days_since_update": days_since_update,
                "days_until_expiry": (expires_at - now).days if expires_at else None,
                "recency_score": recency_score,
                "validity_score": validity_score,
                "temporal_credibility": recency_score * validity_score * (
                    0.95 if validity_score and days_since_update else 1.0
                ),
            }
        except Exception as e:
            logger.error(
                f"Error evaluating temporal provenance: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def evaluate_corroboration(
        self, primary_memory: dict, supporting_memories: list[dict], similarity_scores: list[float]
    ) -> dict:
        """
        Evaluate corroboration of a memory by supporting memories.

        Args:
            primary_memory: The primary memory being evaluated
            supporting_memories: List of supporting memories
            similarity_scores: Similarity scores between primary and supporting

        Returns:
            Corroboration analysis
        """
        try:
            if not supporting_memories:
                return {
                    "corroboration_count": 0,
                    "corroboration_score": 0.0,
                    "is_corroborated": False,
                    "analysis": "No supporting memories available",
                }

            # Filter for truly supporting memories (high similarity)
            strong_support = sum(1 for score in similarity_scores if score > 0.7)
            moderate_support = sum(1 for score in similarity_scores if 0.5 < score <= 0.7)
            weak_support = sum(1 for score in similarity_scores if score <= 0.5)

            # Compute corroboration score
            corroboration_score = (strong_support * 1.0 + moderate_support * 0.5 + weak_support * 0.1) / max(
                len(supporting_memories), 1
            )

            is_corroborated = strong_support > 0 or (strong_support + moderate_support > 2)

            return {
                "corroboration_count": len(supporting_memories),
                "strong_support_count": strong_support,
                "moderate_support_count": moderate_support,
                "weak_support_count": weak_support,
                "corroboration_score": corroboration_score,
                "is_corroborated": is_corroborated,
                "support_distribution": {
                    "strong": strong_support,
                    "moderate": moderate_support,
                    "weak": weak_support,
                },
                "recommendation": self._generate_corroboration_recommendation(corroboration_score, is_corroborated),
            }
        except Exception as e:
            logger.error(
                f"Error evaluating corroboration: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def _assess_base_credibility(self, source_agent_id: str) -> float:
        """Assess base credibility of a source agent."""
        # In a production system, this would look up the agent's history
        # For now, return a default score
        return 0.6

    def _compute_historical_credibility(self, history: list[dict]) -> float:
        """Compute credibility score based on historical performance."""
        if not history:
            return 0.5

        # Count accurate vs inaccurate memories
        accurate_count = sum(1 for h in history if h.get("accurate", False))
        accuracy_rate = accurate_count / len(history) if history else 0.5

        return accuracy_rate

    def _get_assessment_confidence(self, source_history: Optional[list[dict]]) -> float:
        """Get confidence in credibility assessment based on available data."""
        if not source_history:
            return 0.3  # Low confidence without history
        return min(1.0, 0.5 + len(source_history) * 0.05)  # Increase with more history

    def _compute_chain_confidence(self, chain: list[dict]) -> float:
        """Compute overall confidence of a provenance chain."""
        if not chain:
            return 0.0

        # Average confidence of all chain links, with penalty for length
        avg_confidence = sum(link.get("confidence", 0.5) for link in chain) / len(chain)
        depth_penalty = max(0, 1 - len(chain) * 0.1)  # Penalty for deep chains

        return avg_confidence * depth_penalty

    def _generate_chain_analysis(self, chain: list[dict]) -> str:
        """Generate human-readable analysis of provenance chain."""
        if not chain:
            return "No provenance chain available"

        chain_str = " <- ".join(f"Agent {link.get('source_agent', '?')}" for link in chain)
        return f"Provenance chain: {chain_str}"

    def _compute_credibility_score(self, provenance_records: list[dict]) -> float:
        """Compute overall credibility score from provenance records."""
        if not provenance_records:
            return 0.0

        scores = []
        for record in provenance_records:
            source_type = record.get("source_type", "unknown")
            weight = self.source_credibility_weights.get(source_type, 0.5)
            confidence = record.get("confidence", 0.5)
            scores.append(weight * confidence)

        return sum(scores) / len(scores) if scores else 0.0

    def _generate_provenance_evaluation(self, records: list[dict], confidence: float) -> str:
        """Generate human-readable provenance evaluation."""
        source_types = [r.get("source_type") for r in records]
        strong_sources = sum(1 for t in source_types if t in ["direct_input", "user_feedback"])

        if confidence > 0.8 and strong_sources > 0:
            return "Excellent provenance from reliable, direct sources"
        elif confidence > 0.6:
            return "Good provenance with moderate confidence"
        elif confidence > 0.4:
            return "Fair provenance with mixed sources"
        else:
            return "Weak provenance - recommend verification"

    def _generate_corroboration_recommendation(self, corroboration_score: float, is_corroborated: bool) -> str:
        """Generate recommendation based on corroboration."""
        if is_corroborated and corroboration_score > 0.8:
            return "Strong corroboration - memory is well-supported"
        elif is_corroborated:
            return "Moderate corroboration - memory has supporting evidence"
        else:
            return "Limited corroboration - memory should be treated with caution"
