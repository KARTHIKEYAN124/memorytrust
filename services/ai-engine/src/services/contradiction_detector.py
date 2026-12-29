"""NLP-based contradiction detection service."""

import logging
from typing import Optional

import numpy as np

from src.config import settings
from src.logger import get_correlation_id
from src.services.embedding_service import EmbeddingService

logger = logging.getLogger(__name__)


class ContradictionDetector:
    """Service for detecting contradictions between memories using semantic analysis."""

    def __init__(self, embedding_service: EmbeddingService):
        """Initialize contradiction detector.

        Args:
            embedding_service: Service for computing embeddings and similarity
        """
        self.embedding_service = embedding_service
        self.similarity_threshold = settings.contradiction_threshold

    def detect_contradiction(
        self, memory1_content: str, memory2_content: str, return_analysis: bool = True
    ) -> dict:
        """
        Detect if two memory contents contradict each other.

        Uses semantic similarity combined with logical analysis to identify contradictions.

        Args:
            memory1_content: First memory content
            memory2_content: Second memory content
            return_analysis: Whether to return detailed analysis

        Returns:
            Dictionary with contradiction detection results
        """
        try:
            # Compute semantic similarity
            similarity_result = self.embedding_service.semantic_similarity(
                memory1_content, memory2_content, return_embedding=False
            )
            semantic_similarity = similarity_result["similarity_score"]

            # Analyze for contradictions
            analysis = self._analyze_contradiction(
                memory1_content, memory2_content, semantic_similarity
            )

            # Determine if contradiction exists
            contradiction_score = analysis["contradiction_score"]
            contradiction_detected = contradiction_score >= self.similarity_threshold

            result = {
                "contradiction_detected": contradiction_detected,
                "confidence_score": contradiction_score,
                "contradiction_type": analysis["contradiction_type"],
                "semantic_similarity": semantic_similarity,
            }

            if return_analysis:
                result["analysis"] = analysis

            logger.info(
                f"Contradiction detection completed: score={contradiction_score:.2f}",
                extra={"correlation_id": get_correlation_id()},
            )

            return result
        except Exception as e:
            logger.error(
                f"Error detecting contradiction: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def detect_multiple_contradictions(
        self, source_memory: str, comparison_memories: list[str], top_k: int = 10
    ) -> list[dict]:
        """
        Detect contradictions between source memory and multiple comparison memories.

        Args:
            source_memory: Source memory content
            comparison_memories: List of memories to compare against
            top_k: Number of top contradictions to return

        Returns:
            List of contradictions sorted by confidence score
        """
        try:
            contradictions = []

            for idx, memory in enumerate(comparison_memories):
                result = self.detect_contradiction(source_memory, memory)
                if result["contradiction_detected"]:
                    result["comparison_index"] = idx
                    contradictions.append(result)

            # Sort by contradiction confidence (highest first)
            contradictions.sort(key=lambda x: x["confidence_score"], reverse=True)

            logger.info(
                f"Found {len(contradictions)} contradictions in {len(comparison_memories)} comparisons",
                extra={"correlation_id": get_correlation_id()},
            )

            return contradictions[:top_k]
        except Exception as e:
            logger.error(
                f"Error detecting multiple contradictions: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def _analyze_contradiction(
        self, text1: str, text2: str, semantic_similarity: float
    ) -> dict:
        """
        Analyze the nature of contradiction between two texts.

        Args:
            text1: First text
            text2: Second text
            semantic_similarity: Pre-computed semantic similarity

        Returns:
            Analysis dictionary with contradiction type and score
        """
        analysis = {
            "contradiction_type": "none",
            "contradiction_score": 0.0,
            "reasoning": [],
        }

        # 1. Check for direct negation
        negation_score = self._check_negation(text1, text2)
        if negation_score > 0:
            analysis["contradiction_type"] = "factual"
            analysis["contradiction_score"] = negation_score
            analysis["reasoning"].append("Direct factual negation detected")
            return analysis

        # 2. Check for temporal contradiction
        temporal_score = self._check_temporal_contradiction(text1, text2)
        if temporal_score > 0:
            analysis["contradiction_type"] = "temporal"
            analysis["contradiction_score"] = temporal_score
            analysis["reasoning"].append("Temporal contradiction detected")
            return analysis

        # 3. Check for logical contradiction
        logical_score = self._check_logical_contradiction(text1, text2)
        if logical_score > 0:
            analysis["contradiction_type"] = "logical"
            analysis["contradiction_score"] = logical_score
            analysis["reasoning"].append("Logical contradiction detected")
            return analysis

        # 4. Use semantic similarity for detection
        if semantic_similarity < 0.3:  # Low similarity might indicate contradiction
            # Additional check for opposing sentiments or claims
            opposition_score = self._check_opposition(text1, text2)
            if opposition_score > 0:
                analysis["contradiction_type"] = "factual"
                analysis["contradiction_score"] = opposition_score
                analysis["reasoning"].append("Semantic opposition detected")
                return analysis

        return analysis

    def _check_negation(self, text1: str, text2: str) -> float:
        """Check for direct negations (e.g., 'is true' vs 'is false')."""
        negation_patterns = [
            ("true", "false"),
            ("yes", "no"),
            ("correct", "incorrect"),
            ("valid", "invalid"),
            ("exists", "not exist"),
        ]

        text1_lower = text1.lower()
        text2_lower = text2.lower()

        for pattern1, pattern2 in negation_patterns:
            if pattern1 in text1_lower and pattern2 in text2_lower:
                return 0.9
            if pattern2 in text1_lower and pattern1 in text2_lower:
                return 0.9

        return 0.0

    def _check_temporal_contradiction(self, text1: str, text2: str) -> float:
        """Check for temporal contradictions (conflicting timestamps or sequences)."""
        time_indicators = ["before", "after", "earlier", "later", "first", "second", "then"]

        text1_lower = text1.lower()
        text2_lower = text2.lower()

        # Count time-related terms
        time_terms_1 = sum(1 for term in time_indicators if term in text1_lower)
        time_terms_2 = sum(1 for term in time_indicators if term in text2_lower)

        # If both have temporal references, check for conflicts
        if time_terms_1 > 0 and time_terms_2 > 0:
            # Simple heuristic: opposing sequences might indicate contradiction
            if ("before" in text1_lower and "after" in text2_lower) or (
                "after" in text1_lower and "before" in text2_lower
            ):
                return 0.7

        return 0.0

    def _check_logical_contradiction(self, text1: str, text2: str) -> float:
        """Check for logical contradictions using rule-based patterns."""
        # Examples: "all X are Y" vs "no X are Y"
        quantifiers = {
            "all": ["none", "no", "never"],
            "some": ["none", "never"],
            "must": ["cannot", "must not"],
            "can": ["cannot"],
        }

        text1_lower = text1.lower()
        text2_lower = text2.lower()

        for quantifier, opposites in quantifiers.items():
            if quantifier in text1_lower:
                for opposite in opposites:
                    if opposite in text2_lower:
                        return 0.75

        return 0.0

    def _check_opposition(self, text1: str, text2: str) -> float:
        """Check for opposing semantic content."""
        # Compute semantic similarity and use inverse as opposition
        similarity = self.embedding_service.semantic_similarity(text1, text2)[
            "similarity_score"
        ]

        # Very low similarity with high length similarity might indicate opposition
        len_ratio = min(len(text1), len(text2)) / max(len(text1), len(text2))

        if len_ratio > 0.5 and similarity < 0.2:
            return 0.65

        return 0.0

    def analyze_contradictions_cluster(
        self, memories: list[str], clustering: Optional[list[int]] = None
    ) -> dict:
        """
        Analyze contradictions within a cluster of memories.

        Args:
            memories: List of memory contents
            clustering: Optional pre-computed cluster assignments

        Returns:
            Analysis of contradictions within cluster
        """
        try:
            if len(memories) < 2:
                return {"contradiction_count": 0, "contradictions": [], "cluster_coherence": 1.0}

            # Compute pairwise similarities
            similarity_matrix = self.embedding_service.pairwise_similarity(memories)

            contradictions = []
            low_similarity_pairs = 0

            for i in range(len(memories)):
                for j in range(i + 1, len(memories)):
                    similarity = similarity_matrix[i][j]
                    if similarity < 0.4:  # Threshold for potential contradiction
                        low_similarity_pairs += 1
                        contradiction = self.detect_contradiction(memories[i], memories[j])
                        if contradiction["contradiction_detected"]:
                            contradictions.append(
                                {
                                    "memory_indices": (i, j),
                                    "similarity": float(similarity),
                                    **contradiction,
                                }
                            )

            # Compute cluster coherence
            avg_similarity = np.mean(similarity_matrix[np.triu_indices_from(similarity_matrix, k=1)])
            cluster_coherence = float(avg_similarity)

            return {
                "contradiction_count": len(contradictions),
                "contradictions": contradictions,
                "cluster_coherence": cluster_coherence,
                "low_similarity_pairs": low_similarity_pairs,
            }
        except Exception as e:
            logger.error(
                f"Error analyzing contradictions cluster: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise
