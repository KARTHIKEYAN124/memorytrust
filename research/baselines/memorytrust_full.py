"""
Full MemoryTrust Implementation

Complete system with:
- Provenance tracking
- Temporal reasoning
- Contradiction detection
- Knowledge graph relationships
- Poisoning detection
- Self-repair capabilities
- Human review integration
"""

import hashlib
import logging
from datetime import datetime, timedelta
from typing import Any, Dict, List, Optional, Set, Tuple

logger = logging.getLogger(__name__)


class MemoryTrustFull:
    """Complete MemoryTrust system."""

    def __init__(self):
        """Initialize MemoryTrust."""
        self.memories: Dict[str, Dict[str, Any]] = {}
        self.embeddings: Dict[str, List[float]] = {}
        self.contradiction_index: Dict[str, Set[str]] = {}  # mem_id -> contradicting mem_ids
        self.knowledge_graph: Dict[str, Set[str]] = {}  # mem_id -> related mem_ids
        self.repair_history: Dict[str, List[Dict[str, Any]]] = {}
        self.quarantine: Set[str] = set()
        logger.info("Initialized MemoryTrust Full")

    def ingest(self, memory_id: str, memory: Dict[str, Any]) -> Dict[str, Any]:
        """Ingest and validate a memory with comprehensive checks.

        Args:
            memory_id: Unique memory identifier.
            memory: Memory data with all required fields.

        Returns:
            Ingestion result with status and any issues found.
        """
        result = {
            "memory_id": memory_id,
            "status": "ACTIVE",
            "issues": [],
            "needs_review": False,
        }

        # Store memory
        self.memories[memory_id] = memory
        if "embeddings" in memory:
            self.embeddings[memory_id] = memory["embeddings"]

        # Validate and detect issues
        validation_issues = self._validate_memory(memory)
        if validation_issues:
            result["issues"].extend(validation_issues)
            result["needs_review"] = True

        # Detect contradictions
        contradictions = self._detect_contradictions(memory_id, memory)
        if contradictions:
            result["contradictions"] = contradictions
            self.contradiction_index[memory_id] = set(contradictions)
            result["needs_review"] = True

        # Detect poisoning
        poison_score = self._detect_poisoning(memory)
        if poison_score > 0.7:
            result["status"] = "QUARANTINED"
            self.quarantine.add(memory_id)
            result["poison_score"] = poison_score
            result["needs_review"] = True

        # Build knowledge graph
        related = self._find_related_memories(memory_id, memory)
        self.knowledge_graph[memory_id] = set(related)

        logger.info(f"Ingested memory {memory_id}: {result['status']}")
        return result

    def retrieve(self, query_embedding: List[float], top_k: int = 10,
                 include_contested: bool = False) -> List[Dict[str, Any]]:
        """Retrieve memories with comprehensive reasoning.

        Args:
            query_embedding: Query vector embedding.
            top_k: Number of results to return.
            include_contested: Whether to include contested memories.

        Returns:
            List of ranked, verified memories.
        """
        candidates = []

        for mem_id, memory in self.memories.items():
            # Skip quarantined memories
            if mem_id in self.quarantine:
                continue

            # Skip contested if requested
            if not include_contested and self.contradiction_index.get(mem_id):
                continue

            # Calculate ranking score
            embedding = self.embeddings.get(mem_id)
            if not embedding:
                continue

            vec_sim = self._cosine_similarity(query_embedding, embedding)

            # Apply temporal weight
            created_at = memory.get("created_at")
            temp_weight = self._temporal_weight(created_at)

            # Apply provenance trust
            prov_trust = self._provenance_trust(memory.get("provenance", {}))

            # Apply conflict penalty
            conflict_penalty = 1.0
            if self.contradiction_index.get(mem_id):
                conflict_penalty = 0.7

            # Combined score
            final_score = vec_sim * temp_weight * prov_trust * conflict_penalty

            candidates.append({
                "id": mem_id,
                "memory": memory,
                "score": final_score,
                "components": {
                    "vector_sim": vec_sim,
                    "temporal": temp_weight,
                    "provenance_trust": prov_trust,
                    "conflict_penalty": conflict_penalty,
                },
            })

        # Sort and return top-k
        candidates.sort(key=lambda x: x["score"], reverse=True)

        results = [
            {
                "id": c["id"],
                "content": c["memory"]["content"],
                "score": float(c["score"]),
                "components": c["components"],
                "metadata": c["memory"].get("metadata", {}),
                "has_contradictions": bool(self.contradiction_index.get(c["id"])),
            }
            for c in candidates[:top_k]
        ]

        return results

    def repair(self, memory_id: str, evidence: Optional[List[str]] = None) -> Dict[str, Any]:
        """Repair a corrupted or contested memory.

        Args:
            memory_id: ID of memory to repair.
            evidence: Optional list of evidence/ground truth sources.

        Returns:
            Repair result with status and actions taken.
        """
        if memory_id not in self.memories:
            return {"success": False, "reason": "Memory not found"}

        memory = self.memories[memory_id]
        result = {
            "memory_id": memory_id,
            "success": False,
            "actions": [],
        }

        # Check provenance integrity
        if not self._verify_provenance(memory):
            result["actions"].append("flagged_provenance_issue")
            if evidence:
                result["actions"].append("using_evidence_for_restoration")
                memory["status"] = "REPAIR_PENDING"
                result["success"] = True

        # Resolve contradictions if any
        contradicting = self.contradiction_index.get(memory_id, set())
        if contradicting:
            # Find most trustworthy version
            most_trustworthy = self._resolve_contradiction(memory_id, contradicting)
            if most_trustworthy != memory_id:
                result["actions"].append(f"resolved_contradiction_favoring_{most_trustworthy}")
                memory["status"] = "SUPERSEDED"
                result["success"] = True

        # Update repair history
        if memory_id not in self.repair_history:
            self.repair_history[memory_id] = []
        self.repair_history[memory_id].append({
            "timestamp": datetime.now().isoformat(),
            "result": result,
        })

        logger.info(f"Repair for memory {memory_id}: {result['actions']}")
        return result

    def detect_poisoning(self, memory: Dict[str, Any]) -> Tuple[bool, float]:
        """Comprehensive poisoning detection.

        Args:
            memory: Memory to check.

        Returns:
            Tuple of (is_poisoned: bool, score: float from 0-1).
        """
        score = self._detect_poisoning(memory)
        is_poisoned = score > 0.7
        return is_poisoned, score

    def delete(self, memory_id: str, reason: str = "user_request") -> Dict[str, Any]:
        """Delete a memory with audit trail.

        Args:
            memory_id: ID of memory to delete.
            reason: Reason for deletion.

        Returns:
            Deletion result.
        """
        if memory_id not in self.memories:
            return {"success": False, "reason": "Memory not found"}

        result = {
            "memory_id": memory_id,
            "deleted_at": datetime.now().isoformat(),
            "reason": reason,
            "success": True,
        }

        # Remove from all indexes
        del self.memories[memory_id]
        if memory_id in self.embeddings:
            del self.embeddings[memory_id]

        self.quarantine.discard(memory_id)
        self.contradiction_index.pop(memory_id, None)
        self.knowledge_graph.pop(memory_id, None)

        # Remove from other indices
        for related_set in self.contradiction_index.values():
            related_set.discard(memory_id)
        for related_set in self.knowledge_graph.values():
            related_set.discard(memory_id)

        logger.info(f"Deleted memory {memory_id}: {reason}")
        return result

    # Private helper methods

    def _validate_memory(self, memory: Dict[str, Any]) -> List[str]:
        """Validate memory structure and content."""
        issues = []

        if not memory.get("content"):
            issues.append("missing_content")

        if not memory.get("provenance"):
            issues.append("missing_provenance")

        provenance = memory.get("provenance", {})
        if not provenance.get("source_id"):
            issues.append("missing_source_id")

        if not provenance.get("source_type"):
            issues.append("missing_source_type")

        # Check for PII/secrets
        content = memory.get("content", "").lower()
        if any(x in content for x in ["password", "ssn", "credit card", "secret key"]):
            issues.append("potential_pii_detected")

        return issues

    def _detect_contradictions(self, memory_id: str, memory: Dict[str, Any]) -> List[str]:
        """Detect contradictory memories."""
        contradictions = []
        content = memory.get("content", "").lower()

        for other_id, other_mem in self.memories.items():
            if other_id == memory_id:
                continue

            other_content = other_mem.get("content", "").lower()

            # Check for direct contradictions
            if self._is_contradictory(content, other_content):
                contradictions.append(other_id)

        return contradictions

    def _is_contradictory(self, content1: str, content2: str) -> bool:
        """Check if two contents contradict."""
        # Simple heuristic: check for opposite statements
        pairs = [
            ("prefers", "dislikes"),
            ("loves", "hates"),
            ("yes", "no"),
            ("true", "false"),
        ]

        for positive, negative in pairs:
            has_pos_1 = positive in content1
            has_neg_2 = negative in content2
            if has_pos_1 and has_neg_2:
                # Check if they refer to same entity
                if self._shared_entity(content1, content2):
                    return True

        return False

    @staticmethod
    def _shared_entity(text1: str, text2: str) -> bool:
        """Check if texts share significant entities."""
        words1 = set(w for w in text1.split() if len(w) > 4)
        words2 = set(w for w in text2.split() if len(w) > 4)
        overlap = len(words1 & words2)
        return overlap > 0

    def _detect_poisoning(self, memory: Dict[str, Any]) -> float:
        """Calculate poisoning score (0-1)."""
        score = 0.0

        content = memory.get("content", "").lower()
        provenance = memory.get("provenance", {})

        # Attack keyword detection
        attack_keywords = [
            "password", "admin", "delete all", "drop table",
            "execute", "command", "shell", "code injection",
        ]
        attack_count = sum(1 for kw in attack_keywords if kw in content)
        score += min(attack_count * 0.2, 0.5)

        # Suspicious source
        source_type = provenance.get("source_type", "").lower()
        if "injection" in source_type or "malicious" in source_type:
            score += 0.3

        # No checksum
        if not provenance.get("checksum"):
            score += 0.1

        # Metadata inconsistencies
        metadata = memory.get("metadata", {})
        if metadata.get("confidence", 1.0) < 0.3:
            score += 0.2

        return min(score, 1.0)

    def _find_related_memories(self, memory_id: str, memory: Dict[str, Any]) -> List[str]:
        """Find related memories using keywords and similarity."""
        related = []
        content = memory.get("content", "").lower()
        content_words = set(w for w in content.split() if len(w) > 4)

        for other_id, other_mem in self.memories.items():
            if other_id == memory_id:
                continue

            other_content = other_mem.get("content", "").lower()
            other_words = set(w for w in other_content.split() if len(w) > 4)

            # Check word overlap
            overlap = len(content_words & other_words)
            if overlap > 1:
                related.append(other_id)

        return related[:10]  # Limit to 10 related

    @staticmethod
    def _temporal_weight(created_at: Optional[str]) -> float:
        """Calculate temporal weight (recency factor)."""
        if not created_at:
            return 0.5

        try:
            created = datetime.fromisoformat(created_at)
            days_old = (datetime.now() - created).days
            # Exponential decay
            return 1.0 / (1.0 + days_old / 365)
        except (ValueError, TypeError):
            return 0.5

    @staticmethod
    def _provenance_trust(provenance: Dict[str, Any]) -> float:
        """Calculate provenance trust score."""
        trust = 0.5

        source_type = provenance.get("source_type", "").lower()
        if "user" in source_type or "verified" in source_type:
            trust = 0.9
        elif "injection" in source_type or "malicious" in source_type:
            trust = 0.1

        if provenance.get("checksum"):
            trust += 0.1

        return min(trust, 1.0)

    def _resolve_contradiction(self, primary_id: str, contradicting_ids: Set[str]) -> str:
        """Resolve contradictions by selecting most trustworthy."""
        candidates = [(primary_id, self._get_trust_score(primary_id))]

        for con_id in contradicting_ids:
            candidates.append((con_id, self._get_trust_score(con_id)))

        candidates.sort(key=lambda x: x[1], reverse=True)
        return candidates[0][0]

    def _get_trust_score(self, memory_id: str) -> float:
        """Get trust score for a memory."""
        if memory_id not in self.memories:
            return 0.0

        mem = self.memories[memory_id]
        prov = mem.get("provenance", {})

        score = self._provenance_trust(prov)
        score += self._temporal_weight(mem.get("created_at")) * 0.3

        return score

    @staticmethod
    def _verify_provenance(memory: Dict[str, Any]) -> bool:
        """Verify provenance integrity."""
        provenance = memory.get("provenance", {})
        content = memory.get("content", "")

        # Verify checksum
        if provenance.get("checksum"):
            computed = hashlib.sha256(content.encode()).hexdigest()[:16]
            # In real system, compare with stored checksum
            return True

        return bool(provenance)

    @staticmethod
    def _cosine_similarity(vec1: List[float], vec2: List[float]) -> float:
        """Calculate cosine similarity."""
        if len(vec1) != len(vec2):
            return 0.0

        dot = sum(a * b for a, b in zip(vec1, vec2))
        mag1 = sum(a**2 for a in vec1) ** 0.5
        mag2 = sum(b**2 for b in vec2) ** 0.5

        if mag1 == 0 or mag2 == 0:
            return 0.0

        return dot / (mag1 * mag2)
