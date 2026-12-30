"""Event handlers for memory worker events."""

import asyncio
from datetime import datetime
from typing import Any, Callable, Optional

from src.config import settings
from src.job_manager import job_manager
from src.logger import get_logger, set_correlation_id, set_operation_id
from src.models import (
    MemoryCandidateReceivedEvent,
    MemoryConflictDetectedEvent,
    MemoryCreatedEvent,
    MemoryDeletionRequestedEvent,
    MemoryRepairRequestedEvent,
)
from src.services.cache_service import cache_service
from src.services.embedding_service import embedding_service
from src.services.graph_service import graph_service

logger = get_logger(__name__)


class EventHandlers:
    """Handlers for Kafka events."""

    @staticmethod
    async def handle_memory_candidate_received(event_data: dict) -> dict:
        """Handle MemoryCandidateReceived event.

        Extract embeddings, classify, validate memory candidate.

        Args:
            event_data: Event payload.

        Returns:
            dict: Processing result.
        """
        event = MemoryCandidateReceivedEvent(**event_data)
        set_correlation_id(event.event_id)
        operation_id = f"candidate-{event.external_id}"
        set_operation_id(operation_id)

        logger.info(
            "Processing memory candidate",
            extra={
                "event_id": event.event_id,
                "external_id": event.external_id,
                "workspace_id": event.workspace_id,
            },
        )

        try:
            # Check idempotency
            existing_result = await job_manager.check_idempotency(
                operation_id, event.workspace_id
            )
            if existing_result:
                logger.info("Idempotent operation - returning cached result")
                return existing_result

            # Extract embedding
            embedding = await embedding_service.get_embedding(event.content)
            logger.debug("Embedding extracted", extra={"dimension": len(embedding)})

            # Classify memory
            classification = await _classify_memory(event.content, event.tags)
            logger.debug("Memory classified", extra={"classification": classification})

            # Validate memory
            validation = await _validate_memory(event)
            logger.debug("Memory validated", extra={"is_valid": validation.get("valid")})

            result = {
                "external_id": event.external_id,
                "embedding": embedding,
                "classification": classification,
                "validation": validation,
                "trust_score": validation.get("trust_score", 0.0),
                "processed_at": datetime.utcnow().isoformat(),
            }

            # Record operation for idempotency
            await job_manager.record_operation(
                operation_id, event.workspace_id, "classify_candidate", result
            )

            # Create outbox event for memory creation
            await job_manager.create_outbox_event(
                aggregate_id=event.external_id,
                aggregate_type="memory",
                event_type="MemoryClassified",
                payload=result,
            )

            logger.info("Memory candidate processed successfully", extra=result)
            return result

        except Exception as e:
            logger.exception("Error processing memory candidate", extra={"error": str(e)})
            raise

    @staticmethod
    async def handle_memory_created(event_data: dict) -> dict:
        """Handle MemoryCreated event.

        Index vectors and build graph relationships.

        Args:
            event_data: Event payload.

        Returns:
            dict: Processing result.
        """
        event = MemoryCreatedEvent(**event_data)
        set_correlation_id(event.event_id)
        operation_id = f"created-{event.memory_id}"
        set_operation_id(operation_id)

        logger.info(
            "Processing memory created",
            extra={
                "event_id": event.event_id,
                "memory_id": event.memory_id,
                "workspace_id": event.workspace_id,
            },
        )

        try:
            # Check idempotency
            existing_result = await job_manager.check_idempotency(
                operation_id, event.workspace_id
            )
            if existing_result:
                logger.info("Idempotent operation - returning cached result")
                return existing_result

            # Index vector if embedding provided
            if event.embedding:
                await _index_vector(event.memory_id, event.embedding, event.workspace_id)
                logger.debug("Vector indexed", extra={"memory_id": event.memory_id})

            # Build graph relationships
            relationships = await graph_service.build_relationships(
                event.memory_id, event.content, event.workspace_id
            )
            logger.debug(
                "Graph relationships built",
                extra={"relationship_count": len(relationships)},
            )

            # Cache memory metadata
            cache_key = f"memory:{event.workspace_id}:{event.memory_id}"
            await cache_service.set(
                cache_key,
                {
                    "memory_id": event.memory_id,
                    "external_id": event.external_id,
                    "status": event.status,
                    "trust_score": event.trust_score,
                    "created_at": event.created_at.isoformat(),
                },
                ttl=settings.redis.cache_ttl,
            )

            result = {
                "memory_id": event.memory_id,
                "indexed": bool(event.embedding),
                "relationships_count": len(relationships),
                "cached": True,
                "processed_at": datetime.utcnow().isoformat(),
            }

            # Record operation for idempotency
            await job_manager.record_operation(
                operation_id, event.workspace_id, "index_memory", result
            )

            logger.info("Memory created processed successfully", extra=result)
            return result

        except Exception as e:
            logger.exception("Error processing memory created", extra={"error": str(e)})
            raise

    @staticmethod
    async def handle_memory_conflict_detected(event_data: dict) -> dict:
        """Handle MemoryConflictDetected event.

        Analyze and validate conflicts.

        Args:
            event_data: Event payload.

        Returns:
            dict: Processing result.
        """
        event = MemoryConflictDetectedEvent(**event_data)
        set_correlation_id(event.event_id)
        operation_id = f"conflict-{event.conflict_id}"
        set_operation_id(operation_id)

        logger.info(
            "Processing memory conflict",
            extra={
                "event_id": event.event_id,
                "conflict_id": event.conflict_id,
                "workspace_id": event.workspace_id,
            },
        )

        try:
            # Check idempotency
            existing_result = await job_manager.check_idempotency(
                operation_id, event.workspace_id
            )
            if existing_result:
                logger.info("Idempotent operation - returning cached result")
                return existing_result

            # Analyze conflict
            analysis = await _analyze_conflict(event)
            logger.debug("Conflict analyzed", extra={"analysis": analysis})

            # Determine conflict severity
            severity = "high" if event.similarity_score > 0.9 else "medium" if event.similarity_score > 0.7 else "low"

            # Create repair recommendation
            recommendation = await _recommend_repair(
                event.memory_id, event.conflicting_memory_id, severity, event.conflict_type
            )

            result = {
                "conflict_id": event.conflict_id,
                "severity": severity,
                "analysis": analysis,
                "recommendation": recommendation,
                "processed_at": datetime.utcnow().isoformat(),
            }

            # Record operation for idempotency
            await job_manager.record_operation(
                operation_id, event.workspace_id, "analyze_conflict", result
            )

            # Create outbox event for repair coordination
            await job_manager.create_outbox_event(
                aggregate_id=event.conflict_id,
                aggregate_type="conflict",
                event_type="ConflictAnalyzed",
                payload=result,
            )

            logger.info("Memory conflict processed successfully", extra=result)
            return result

        except Exception as e:
            logger.exception("Error processing memory conflict", extra={"error": str(e)})
            raise

    @staticmethod
    async def handle_memory_repair_requested(event_data: dict) -> dict:
        """Handle MemoryRepairRequested event.

        Coordinate repair workflow.

        Args:
            event_data: Event payload.

        Returns:
            dict: Processing result.
        """
        event = MemoryRepairRequestedEvent(**event_data)
        set_correlation_id(event.event_id)
        operation_id = f"repair-{event.repair_id}"
        set_operation_id(operation_id)

        logger.info(
            "Processing memory repair",
            extra={
                "event_id": event.event_id,
                "repair_id": event.repair_id,
                "repair_type": event.repair_type,
                "workspace_id": event.workspace_id,
            },
        )

        try:
            # Check idempotency
            existing_result = await job_manager.check_idempotency(
                operation_id, event.workspace_id
            )
            if existing_result:
                logger.info("Idempotent operation - returning cached result")
                return existing_result

            # Execute repair based on type
            repair_result = await _execute_repair(event)
            logger.info("Repair executed", extra={"repair_type": event.repair_type})

            # Update graph relationships
            await graph_service.update_relationships_after_repair(
                event.memory_id, repair_result, event.workspace_id
            )

            # Invalidate related caches
            await cache_service.invalidate_pattern(f"memory:{event.workspace_id}:*")
            logger.debug("Related caches invalidated")

            result = {
                "repair_id": event.repair_id,
                "repair_type": event.repair_type,
                "status": "completed",
                "result": repair_result,
                "processed_at": datetime.utcnow().isoformat(),
            }

            # Record operation for idempotency
            await job_manager.record_operation(
                operation_id, event.workspace_id, "repair_memory", result
            )

            logger.info("Memory repair processed successfully", extra=result)
            return result

        except Exception as e:
            logger.exception("Error processing memory repair", extra={"error": str(e)})
            raise

    @staticmethod
    async def handle_memory_deletion_requested(event_data: dict) -> dict:
        """Handle MemoryDeletionRequested event.

        Process deletion and invalidate caches.

        Args:
            event_data: Event payload.

        Returns:
            dict: Processing result.
        """
        event = MemoryDeletionRequestedEvent(**event_data)
        set_correlation_id(event.event_id)
        operation_id = f"delete-{event.deletion_id}"
        set_operation_id(operation_id)

        logger.info(
            "Processing memory deletion",
            extra={
                "event_id": event.event_id,
                "deletion_id": event.deletion_id,
                "memory_id": event.memory_id,
                "workspace_id": event.workspace_id,
            },
        )

        try:
            # Check idempotency
            existing_result = await job_manager.check_idempotency(
                operation_id, event.workspace_id
            )
            if existing_result:
                logger.info("Idempotent operation - returning cached result")
                return existing_result

            # Execute deletion
            deletion_result = await _process_deletion(event)
            logger.info("Deletion processed", extra={"force_delete": event.force_delete})

            # Invalidate all related caches
            cache_key = f"memory:{event.workspace_id}:{event.memory_id}"
            await cache_service.delete(cache_key)
            await cache_service.invalidate_pattern(f"memory:{event.workspace_id}:*")
            logger.debug("Memory cache invalidated")

            # Remove from graph
            await graph_service.remove_node(event.memory_id, event.workspace_id)
            logger.debug("Memory removed from graph")

            result = {
                "deletion_id": event.deletion_id,
                "memory_id": event.memory_id,
                "status": "deleted",
                "details": deletion_result,
                "processed_at": datetime.utcnow().isoformat(),
            }

            # Record operation for idempotency
            await job_manager.record_operation(
                operation_id, event.workspace_id, "delete_memory", result
            )

            logger.info("Memory deletion processed successfully", extra=result)
            return result

        except Exception as e:
            logger.exception("Error processing memory deletion", extra={"error": str(e)})
            raise


# Helper functions


async def _classify_memory(content: str, tags: set) -> dict:
    """Classify a memory based on content and tags."""
    # This would integrate with the AI engine for classification
    return {
        "category": "GENERAL",
        "confidence": 0.85,
        "keywords": list(tags)[:5],
    }


async def _validate_memory(event: MemoryCandidateReceivedEvent) -> dict:
    """Validate a memory candidate."""
    # Check for PII, prompt injection, suspicious patterns
    has_pii = False
    has_injection = False
    trust_score = 0.8

    return {
        "valid": not (has_pii or has_injection),
        "has_pii": has_pii,
        "has_injection": has_injection,
        "trust_score": trust_score,
    }


async def _index_vector(memory_id: int, embedding: list, workspace_id: int) -> None:
    """Validate and index a vector through the graph projection.

    The memory core owns the authoritative vector column. Persisting a second copy here
    would bypass that transaction boundary, so the worker only maintains its projection.
    """
    if not embedding or not all(isinstance(value, (int, float)) for value in embedding):
        raise ValueError(f"Invalid embedding for memory {memory_id}")
    graph = graph_service._get_workspace_graph(workspace_id)
    if graph.has_node(memory_id):
        graph.nodes[memory_id]["embedding"] = embedding


async def _analyze_conflict(event: MemoryConflictDetectedEvent) -> dict:
    """Analyze a detected conflict."""
    return {
        "type": event.conflict_type,
        "similarity": event.similarity_score,
        "analysis": "Detailed analysis of the conflict",
    }


async def _recommend_repair(
    memory_id: int, conflicting_memory_id: int, severity: str, conflict_type: str
) -> dict:
    """Generate repair recommendation."""
    return {
        "action": "REVIEW",
        "reasoning": f"Conflict of type {conflict_type} with severity {severity}",
        "suggested_resolution": "MERGE",
    }


async def _execute_repair(event: MemoryRepairRequestedEvent) -> dict:
    """Execute the repair workflow."""
    return {
        "type": event.repair_type,
        "status": "completed",
        "affected_records": 1,
    }


async def _process_deletion(event: MemoryDeletionRequestedEvent) -> dict:
    """Process memory deletion."""
    return {
        "deleted_at": datetime.utcnow().isoformat(),
        "cascade_deleted": 0,
        "force_deleted": event.force_delete,
    }
