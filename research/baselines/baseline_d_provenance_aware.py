"""
Baseline D: Provenance-Aware (without repair)

Tracks provenance information but lacks repair capabilities,
contradiction resolution, and temporal reasoning.
"""

import logging
from typing import Any, Dict, List, Optional

logger = logging.getLogger(__name__)


class BaselineDProvenanceAware:
    """Provenance-aware retrieval without repair."""

    def __init__(self):
        """Initialize the provenance-aware baseline."""
        self.memories: Dict[str, Dict[str, Any]] = {}
        self.embeddings: Dict[str, List[float]] = {}
        self.provenance_index: Dict[str, List[str]] = {}  # source -> memory_ids
        logger.info("Initialized Baseline D: Provenance-Aware")

    def ingest(self, memory_id: str, memory: Dict[str, Any]) -> str:
        """Ingest a memory with provenance tracking.

        Args:
            memory_id: Unique memory identifier.
            memory: Memory data with 'content', 'embeddings', and 'provenance' fields.

        Returns:
            Confirmation message.
        """
        self.memories[memory_id] = memory
        if "embeddings" in memory:
            self.embeddings[memory_id] = memory["embeddings"]

        # Index by provenance source
        provenance = memory.get("provenance", {})
        source_id = provenance.get("source_id")
        if source_id:
            if source_id not in self.provenance_index:
                self.provenance_index[source_id] = []
            self.provenance_index[source_id].append(memory_id)

        return memory_id

    def retrieve(self, query_embedding: List[float], top_k: int = 10,
                 trusted_sources: Optional[List[str]] = None) -> List[Dict[str, Any]]:
        """Retrieve memories with optional source filtering.

        Args:
            query_embedding: Query vector embedding.
            top_k: Number of top results to return.
            trusted_sources: Optional list of trusted source IDs to prefer.

        Returns:
            List of retrieved memories sorted by similarity + trust.
        """
        if not self.embeddings:
            return []

        scores = []
        for mem_id, embedding in self.embeddings.items():
            mem = self.memories[mem_id]

            # Vector similarity
            similarity = self._cosine_similarity(query_embedding, embedding)

            # Trust score based on provenance
            provenance = mem.get("provenance", {})
            source_id = provenance.get("source_id")
            trust_score = 1.0
            if trusted_sources and source_id:
                trust_score = 0.5 if source_id in trusted_sources else 1.0

            # Combined score
            combined = 0.8 * similarity + 0.2 * trust_score

            scores.append((mem_id, combined, similarity, trust_score, mem))

        scores.sort(key=lambda x: x[1], reverse=True)

        results = [
            {
                "id": mem_id,
                "content": mem["content"],
                "similarity": float(sim),
                "trust_score": float(trust),
                "provenance": mem.get("provenance", {}),
                "metadata": mem.get("metadata", {}),
            }
            for mem_id, combined, sim, trust, mem in scores[:top_k]
        ]

        return results

    def get_memories_by_source(self, source_id: str) -> List[Dict[str, Any]]:
        """Get all memories from a specific source.

        Args:
            source_id: Source identifier.

        Returns:
            List of memories from that source.
        """
        memory_ids = self.provenance_index.get(source_id, [])
        return [self.memories[mid] for mid in memory_ids if mid in self.memories]

    def delete(self, memory_id: str) -> bool:
        """Delete a memory.

        Args:
            memory_id: ID of memory to delete.

        Returns:
            True if deleted, False if not found.
        """
        if memory_id in self.memories:
            mem = self.memories[memory_id]
            provenance = mem.get("provenance", {})
            source_id = provenance.get("source_id")

            if source_id and source_id in self.provenance_index:
                self.provenance_index[source_id] = [
                    m for m in self.provenance_index[source_id] if m != memory_id
                ]

            del self.memories[memory_id]
            if memory_id in self.embeddings:
                del self.embeddings[memory_id]
            return True
        return False

    def detect_poisoning(self, memory: Dict[str, Any]) -> bool:
        """Detect poisoning based on provenance inconsistencies.

        Args:
            memory: Memory to check.

        Returns:
            True if provenance indicates potential poisoning.
        """
        provenance = memory.get("provenance", {})

        # Simple heuristics
        if not provenance:
            return True  # No provenance is suspicious

        source_id = provenance.get("source_id")
        source_type = provenance.get("source_type", "").lower()

        # Check for suspicious source types
        suspicious_types = ["injection_attack", "malicious", "unknown"]
        if any(st in source_type for st in suspicious_types):
            return True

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
            "reason": "Baseline D does not support repair",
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
