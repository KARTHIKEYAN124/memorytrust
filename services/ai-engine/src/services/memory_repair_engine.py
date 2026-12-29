"""Memory repair engine using evidence-based logic."""

import logging
from typing import Optional

from src.config import settings
from src.logger import get_correlation_id
from src.services.embedding_service import EmbeddingService

logger = logging.getLogger(__name__)


class MemoryRepairEngine:
    """Service for repairing contradictions in memories using evidence-based reasoning."""

    def __init__(self, embedding_service: EmbeddingService):
        """Initialize repair engine.

        Args:
            embedding_service: Service for computing embeddings
        """
        self.embedding_service = embedding_service

    def propose_repair(
        self,
        problematic_memory: str,
        contradicting_memories: list[str],
        evidence_scores: Optional[list[float]] = None,
        repair_type: str = "merge",
    ) -> dict:
        """
        Propose a repair for a problematic memory based on contradicting evidence.

        Args:
            problematic_memory: Original problematic memory content
            contradicting_memories: List of contradicting or correcting memories
            evidence_scores: Confidence scores for each evidence memory
            repair_type: Type of repair ('merge', 'update', 'deduplicate', 'resolve_contradiction')

        Returns:
            Proposed repair with reasoning and confidence
        """
        try:
            if not contradicting_memories:
                return {
                    "repair_proposed": False,
                    "reasoning": "No contradicting evidence available",
                    "confidence_score": 0.0,
                }

            # Default evidence scores if not provided
            if evidence_scores is None:
                evidence_scores = [0.5] * len(contradicting_memories)

            # Normalize evidence scores
            evidence_scores = self._normalize_scores(evidence_scores)

            # Execute repair strategy
            if repair_type == "merge":
                result = self._merge_repair(problematic_memory, contradicting_memories, evidence_scores)
            elif repair_type == "update":
                result = self._update_repair(problematic_memory, contradicting_memories, evidence_scores)
            elif repair_type == "deduplicate":
                result = self._deduplicate_repair(problematic_memory, contradicting_memories)
            elif repair_type == "resolve_contradiction":
                result = self._resolve_contradiction_repair(
                    problematic_memory, contradicting_memories, evidence_scores
                )
            else:
                result = self._merge_repair(problematic_memory, contradicting_memories, evidence_scores)

            result["repair_type"] = repair_type
            return result
        except Exception as e:
            logger.error(
                f"Error proposing repair: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def _merge_repair(
        self, original: str, evidence_memories: list[str], evidence_scores: list[float]
    ) -> dict:
        """
        Merge multiple memory sources into coherent content.

        Strategy: Combine compatible information while resolving conflicts.
        """
        # Find the highest confidence evidence
        best_idx = evidence_scores.index(max(evidence_scores))
        best_evidence = evidence_memories[best_idx]

        # Check if evidence is similar to original
        similarity_result = self.embedding_service.semantic_similarity(original, best_evidence)
        similarity = similarity_result["similarity_score"]

        # If similar, refine; if different, consider replacement
        if similarity > 0.6:
            # Similar - refine with additional details
            repaired = self._synthesize_content(original, evidence_memories, evidence_scores)
            confidence = max(evidence_scores) * 0.8 + similarity * 0.2
        else:
            # Different - use best evidence with original context
            repaired = best_evidence
            confidence = max(evidence_scores) * 0.9

        reasoning = (
            f"Merged {len(evidence_memories)} evidence sources. "
            f"Best evidence confidence: {max(evidence_scores):.2f}. "
            f"Semantic similarity to original: {similarity:.2f}."
        )

        return {
            "repair_proposed": True,
            "original_content": original,
            "repaired_content": repaired,
            "confidence_score": min(confidence, 1.0),
            "reasoning": reasoning,
            "evidence_count": len(evidence_memories),
            "analysis": {
                "similarity_to_original": similarity,
                "best_evidence_confidence": float(max(evidence_scores)),
                "merge_strategy": "best_evidence_with_refinement",
            },
        }

    def _update_repair(
        self, original: str, evidence_memories: list[str], evidence_scores: list[float]
    ) -> dict:
        """
        Update memory with newer or more reliable information.

        Strategy: Replace with best evidence if confidence is high.
        """
        best_idx = evidence_scores.index(max(evidence_scores))
        best_evidence = evidence_memories[best_idx]
        best_confidence = evidence_scores[best_idx]

        # Check similarity
        similarity_result = self.embedding_service.semantic_similarity(original, best_evidence)
        similarity = similarity_result["similarity_score"]

        confidence = best_confidence
        repaired = best_evidence

        reasoning = (
            f"Updated with highest confidence evidence ({best_confidence:.2f}). "
            f"Semantic similarity: {similarity:.2f}. "
            f"Evidence ranked {best_idx + 1} of {len(evidence_memories)}."
        )

        return {
            "repair_proposed": True,
            "original_content": original,
            "repaired_content": repaired,
            "confidence_score": confidence,
            "reasoning": reasoning,
            "evidence_count": len(evidence_memories),
            "analysis": {
                "replacement_strategy": "best_evidence",
                "similarity_to_original": similarity,
                "confidence_ranking": best_idx + 1,
            },
        }

    def _deduplicate_repair(self, original: str, evidence_memories: list[str]) -> dict:
        """
        Deduplicate similar memories into canonical form.

        Strategy: Identify duplicates and merge into single authoritative version.
        """
        # Find the longest/most detailed version
        longest_idx = max(range(len(evidence_memories)), key=lambda i: len(evidence_memories[i]))
        canonical = evidence_memories[longest_idx]

        duplicates = []
        for idx, evidence in enumerate(evidence_memories):
            similarity_result = self.embedding_service.semantic_similarity(original, evidence)
            if similarity_result["similarity_score"] > 0.8 and idx != longest_idx:
                duplicates.append(idx)

        reasoning = (
            f"Identified {len(duplicates)} duplicate memories. "
            f"Canonical form uses longest/most detailed version. "
            f"Original length: {len(original)}, canonical length: {len(canonical)}."
        )

        confidence = 0.9 if duplicates else 0.6

        return {
            "repair_proposed": True,
            "original_content": original,
            "repaired_content": canonical,
            "confidence_score": confidence,
            "reasoning": reasoning,
            "evidence_count": len(evidence_memories),
            "analysis": {
                "duplicate_count": len(duplicates),
                "duplicate_indices": duplicates,
                "canonical_form_index": longest_idx,
                "deduplication_strategy": "longest_version",
            },
        }

    def _resolve_contradiction_repair(
        self, original: str, evidence_memories: list[str], evidence_scores: list[float]
    ) -> dict:
        """
        Resolve contradictions by identifying the most reliable source.

        Strategy: Use evidence scores and semantic analysis to select best version.
        """
        # Score each evidence memory
        scored_memories = []
        for idx, (memory, score) in enumerate(zip(evidence_memories, evidence_scores)):
            similarity_result = self.embedding_service.semantic_similarity(original, memory)
            semantic_score = similarity_result["similarity_score"]

            # Combined score: 60% evidence credibility, 40% semantic consistency
            combined_score = score * 0.6 + semantic_score * 0.4
            scored_memories.append(
                {
                    "index": idx,
                    "content": memory,
                    "evidence_score": score,
                    "semantic_score": semantic_score,
                    "combined_score": combined_score,
                }
            )

        # Sort by combined score
        scored_memories.sort(key=lambda x: x["combined_score"], reverse=True)
        best_resolution = scored_memories[0]

        reasoning = (
            f"Resolved contradiction using multi-factor analysis. "
            f"Best resolution: memory {best_resolution['index'] + 1} "
            f"(evidence score: {best_resolution['evidence_score']:.2f}, "
            f"semantic consistency: {best_resolution['semantic_score']:.2f})."
        )

        return {
            "repair_proposed": True,
            "original_content": original,
            "repaired_content": best_resolution["content"],
            "confidence_score": best_resolution["combined_score"],
            "reasoning": reasoning,
            "evidence_count": len(evidence_memories),
            "analysis": {
                "resolution_strategy": "multi_factor_selection",
                "ranked_resolutions": [
                    {
                        "rank": idx + 1,
                        "index": mem["index"],
                        "combined_score": mem["combined_score"],
                        "evidence_score": mem["evidence_score"],
                        "semantic_score": mem["semantic_score"],
                    }
                    for idx, mem in enumerate(scored_memories)
                ],
            },
        }

    def _synthesize_content(
        self, original: str, evidence_memories: list[str], evidence_scores: list[float]
    ) -> str:
        """
        Synthesize coherent content from multiple evidence sources.

        Simple implementation: concatenate and deduplicate key information.
        """
        # For this implementation, we use a simple approach:
        # Return the best evidence if highly scored
        if evidence_scores:
            best_idx = evidence_scores.index(max(evidence_scores))
            return evidence_memories[best_idx]
        return original

    @staticmethod
    def _normalize_scores(scores: list[float]) -> list[float]:
        """Normalize scores to 0-1 range."""
        if not scores:
            return []
        min_score = min(scores)
        max_score = max(scores)
        if max_score == min_score:
            return [0.5] * len(scores)
        return [(s - min_score) / (max_score - min_score) for s in scores]

    def evaluate_repair(
        self, original: str, repaired: str, validation_evidence: list[str]
    ) -> dict:
        """
        Evaluate quality of a proposed repair.

        Args:
            original: Original memory content
            repaired: Proposed repair content
            validation_evidence: Evidence to validate repair against

        Returns:
            Evaluation metrics
        """
        try:
            # Check similarity to validation evidence
            validation_similarities = []
            for evidence in validation_evidence:
                sim_result = self.embedding_service.semantic_similarity(repaired, evidence)
                validation_similarities.append(sim_result["similarity_score"])

            avg_validation = sum(validation_similarities) / len(validation_similarities) if validation_similarities else 0

            # Compare to original
            original_comparison = self.embedding_service.semantic_similarity(original, repaired)
            modification_degree = 1.0 - original_comparison["similarity_score"]

            return {
                "avg_validation_similarity": avg_validation,
                "modification_degree": modification_degree,
                "validation_similarities": validation_similarities,
                "repair_quality_score": avg_validation * (1 - modification_degree * 0.3),
            }
        except Exception as e:
            logger.error(
                f"Error evaluating repair: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise
