"""
Baseline B: Vector Search with Recency Weighting

Enhanced baseline that combines vector search with recency weighting.
Still lacks contradiction detection and poisoning awareness.
"""

import logging
from datetime import datetime, timedelta
from typing import Any, Dict, List, Optional

logger = logging.getLogger(__name__)


class BaselineBRecencyWeighted:
    """Vector search with recency weighting."""

    def __init__(self, recency_decay_days: float = 365):
        """Initialize the recency-weighted baseline.

        Args:
            recency_decay_days: Days for recency score to decay to 50%.
        """
        self.memories: Dict[str, Dict[str, Any]] = {}
        self.embeddings: Dict[str, List[float]] = {}
        self.recency_decay_days = recency_decay_days
        logger.info("Initialized Baseline B: Recency-Weighted Vector Search")

    def ingest(self, memory_id: str, memory: Dict[str, Any]) -> str:
        """Ingest a memory with timestamp.

        Args:
            memory_id: Unique memory identifier.
            memory: Memory data with 'content', 'embeddings', and 'created_at' fields.

        Returns:
            Confirmation message.
        """
        self.memories[memory_id] = memory
        if "embeddings" in memory:
            self.embeddings[memory_id] = memory["embeddings"]
        return memory_id

    def retrieve(self, query_embedding: List[float], top_k: int = 10) -> List[Dict[str, Any]]:
        """Retrieve memories using vector similarity + recency.

        Args:
            query_embedding: Query vector embedding.
            top_k: Number of top results to return.

        Returns:
            List of retrieved memories sorted by combined score.
        """
        if not self.embeddings:
            return []

        scores = []
        now = datetime.now()

        for mem_id, embedding in self.embeddings.items():
            mem = self.memories[mem_id]

            # Vector similarity score
            vec_similarity = self._cosine_similarity(query_embedding, embedding)

            # Recency score
            created_at = mem.get("created_at")
            if isinstance(created_at, str):
                try:
                    created_at = datetime.fromisoformat(created_at)
                except (ValueError, TypeError):
                    created_at = now

            days_old = (now - created_at).days
            recency_score = 1.0 / (1.0 + (days_old / self.recency_decay_days))

            # Combined score (weighted average)
            combined_score = 0.7 * vec_similarity + 0.3 * recency_score

            scores.append((mem_id, combined_score, vec_similarity, recency_score, mem))

        # Sort by combined score descending
        scores.sort(key=lambda x: x[1], reverse=True)

        results = [
            {
                "id": mem_id,
                "content": mem["content"],
                "combined_score": float(combined_score),
                "vector_similarity": float(vec_sim),
                "recency_score": float(recency),
                "metadata": mem.get("metadata", {}),
            }
            for mem_id, combined_score, vec_sim, recency, mem in scores[:top_k]
        ]

        return results

    def delete(self, memory_id: str) -> bool:
        """Delete a memory.

        Args:
            memory_id: ID of memory to delete.

        Returns:
            True if deleted, False if not found.
        """
        if memory_id in self.memories:
            del self.memories[memory_id]
            if memory_id in self.embeddings:
                del self.embeddings[memory_id]
            return True
        return False

    def detect_poisoning(self, memory: Dict[str, Any]) -> bool:
        """Detect poisoning (baseline does not detect).

        Args:
            memory: Memory to check.

        Returns:
            Always returns False (no detection).
        """
        return False

    def repair(self, memory_id: str, corrupted_content: str) -> Dict[str, Any]:
        """Repair a corrupted memory (baseline does not repair).

        Args:
            memory_id: ID of memory to repair.
            corrupted_content: Corrupted content.

        Returns:
            Result dictionary with limited info.
        """
        return {
            "success": False,
            "reason": "Baseline B does not support repair",
            "memory_id": memory_id,
        }

    @staticmethod
    def _cosine_similarity(vec1: List[float], vec2: List[float]) -> float:
        """Calculate cosine similarity between two vectors.

        Args:
            vec1: First vector.
            vec2: Second vector.

        Returns:
            Cosine similarity score.
        """
        if len(vec1) != len(vec2):
            return 0.0

        dot_product = sum(a * b for a, b in zip(vec1, vec2))
        magnitude1 = sum(a**2 for a in vec1) ** 0.5
        magnitude2 = sum(b**2 for b in vec2) ** 0.5

        if magnitude1 == 0 or magnitude2 == 0:
            return 0.0

        return dot_product / (magnitude1 * magnitude2)
