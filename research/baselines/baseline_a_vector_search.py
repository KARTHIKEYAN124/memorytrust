"""
Baseline A: Pure Vector Search

Simple baseline using only vector embeddings for memory retrieval.
No temporal reasoning, contradiction detection, or poisoning awareness.
"""

import logging
from typing import Any, Dict, List, Optional

logger = logging.getLogger(__name__)


class BaselineAVectorSearch:
    """Pure vector search baseline."""

    def __init__(self):
        """Initialize the vector search baseline."""
        self.memories: Dict[str, Dict[str, Any]] = {}
        self.embeddings: Dict[str, List[float]] = {}
        logger.info("Initialized Baseline A: Vector Search")

    def ingest(self, memory_id: str, memory: Dict[str, Any]) -> str:
        """Ingest a memory.

        Args:
            memory_id: Unique memory identifier.
            memory: Memory data with 'content' and 'embeddings' fields.

        Returns:
            Confirmation message.
        """
        self.memories[memory_id] = memory
        if "embeddings" in memory:
            self.embeddings[memory_id] = memory["embeddings"]
        return memory_id

    def retrieve(self, query_embedding: List[float], top_k: int = 10) -> List[Dict[str, Any]]:
        """Retrieve memories using vector similarity.

        Args:
            query_embedding: Query vector embedding.
            top_k: Number of top results to return.

        Returns:
            List of retrieved memories sorted by similarity.
        """
        if not self.embeddings:
            return []

        similarities = []
        for mem_id, embedding in self.embeddings.items():
            similarity = self._cosine_similarity(query_embedding, embedding)
            similarities.append((mem_id, similarity, self.memories[mem_id]))

        # Sort by similarity descending
        similarities.sort(key=lambda x: x[1], reverse=True)

        results = [
            {
                "id": mem_id,
                "content": mem["content"],
                "similarity": float(similarity),
                "metadata": mem.get("metadata", {}),
            }
            for mem_id, similarity, mem in similarities[:top_k]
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
            "reason": "Baseline A does not support repair",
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
