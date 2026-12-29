"""
Baseline C: Hybrid Semantic + Keyword Search

Combines vector semantics with keyword matching.
Still lacks provenance awareness and comprehensive poisoning detection.
"""

import logging
from typing import Any, Dict, List, Set

logger = logging.getLogger(__name__)


class BaselineCHybrid:
    """Hybrid semantic and keyword search."""

    def __init__(self):
        """Initialize the hybrid search baseline."""
        self.memories: Dict[str, Dict[str, Any]] = {}
        self.embeddings: Dict[str, List[float]] = {}
        self.keywords: Dict[str, Set[str]] = {}
        logger.info("Initialized Baseline C: Hybrid Semantic + Keyword Search")

    def ingest(self, memory_id: str, memory: Dict[str, Any]) -> str:
        """Ingest a memory with keyword extraction.

        Args:
            memory_id: Unique memory identifier.
            memory: Memory data with 'content' and optionally 'embeddings' fields.

        Returns:
            Confirmation message.
        """
        self.memories[memory_id] = memory
        if "embeddings" in memory:
            self.embeddings[memory_id] = memory["embeddings"]

        # Extract keywords
        content = memory.get("content", "").lower()
        keywords = self._extract_keywords(content)
        self.keywords[memory_id] = keywords

        return memory_id

    def retrieve(self, query: str, query_embedding: Optional[List[float]] = None,
                 top_k: int = 10) -> List[Dict[str, Any]]:
        """Retrieve memories using hybrid approach.

        Args:
            query: Query text.
            query_embedding: Optional query vector embedding.
            top_k: Number of top results to return.

        Returns:
            List of retrieved memories sorted by combined score.
        """
        if not self.memories:
            return []

        query_keywords = self._extract_keywords(query)
        scores = []

        for mem_id in self.memories:
            mem = self.memories[mem_id]

            # Semantic similarity (if embedding provided)
            semantic_score = 0.0
            if query_embedding and mem_id in self.embeddings:
                semantic_score = self._cosine_similarity(query_embedding,
                                                         self.embeddings[mem_id])

            # Keyword overlap score
            keyword_score = self._keyword_overlap(query_keywords, self.keywords[mem_id])

            # Combined score
            combined_score = 0.6 * semantic_score + 0.4 * keyword_score

            scores.append((mem_id, combined_score, semantic_score, keyword_score, mem))

        # Sort by combined score
        scores.sort(key=lambda x: x[1], reverse=True)

        results = [
            {
                "id": mem_id,
                "content": mem["content"],
                "combined_score": float(combined_score),
                "semantic_score": float(semantic),
                "keyword_score": float(keyword),
                "metadata": mem.get("metadata", {}),
            }
            for mem_id, combined_score, semantic, keyword, mem in scores[:top_k]
        ]

        return results

    def delete(self, memory_id: str) -> bool:
        """Delete a memory.

        Args:
            memory_id: ID of memory to delete.

        Returns:
            True if deleted, False if not found.
        """
        success = False
        if memory_id in self.memories:
            del self.memories[memory_id]
            success = True
        if memory_id in self.embeddings:
            del self.embeddings[memory_id]
        if memory_id in self.keywords:
            del self.keywords[memory_id]
        return success

    def detect_poisoning(self, memory: Dict[str, Any]) -> bool:
        """Basic poisoning detection (checks for suspicious keywords).

        Args:
            memory: Memory to check.

        Returns:
            True if suspicious keywords detected.
        """
        content = memory.get("content", "").lower()
        suspicious = ["password", "secret", "admin", "delete", "drop", "exec"]
        return any(word in content for word in suspicious)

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
            "reason": "Baseline C does not support repair",
            "memory_id": memory_id,
        }

    @staticmethod
    def _extract_keywords(text: str, top_n: int = 20) -> Set[str]:
        """Extract keywords from text.

        Args:
            text: Text to extract keywords from.
            top_n: Maximum number of keywords.

        Returns:
            Set of keywords.
        """
        # Simple keyword extraction: split and filter
        words = text.lower().split()
        # Filter out common stopwords
        stopwords = {
            "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for",
            "of", "is", "are", "was", "were", "be", "been", "being",
        }
        keywords = set(w.strip(".,!?") for w in words if w not in stopwords and len(w) > 3)
        return keywords

    @staticmethod
    def _keyword_overlap(keywords1: Set[str], keywords2: Set[str]) -> float:
        """Calculate keyword overlap similarity.

        Args:
            keywords1: First set of keywords.
            keywords2: Second set of keywords.

        Returns:
            Jaccard similarity score.
        """
        if not keywords1 or not keywords2:
            return 0.0

        intersection = len(keywords1 & keywords2)
        union = len(keywords1 | keywords2)
        return intersection / union if union > 0 else 0.0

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
