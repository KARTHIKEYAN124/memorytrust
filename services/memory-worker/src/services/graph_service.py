"""Graph service for memory relationship management."""

import logging
from typing import Any, Optional

import networkx as nx

from src.logger import get_logger

logger = get_logger(__name__)


class GraphService:
    """Service for managing memory relationships as a graph."""

    def __init__(self):
        """Initialize graph service."""
        # In-memory graph for now; could be backed by Neo4j in production
        self.graphs: dict[int, nx.DiGraph] = {}

    async def initialize(self) -> None:
        """Initialize graph service."""
        logger.info("Graph service initialized")

    async def cleanup(self) -> None:
        """Clean up graph service."""
        self.graphs.clear()
        logger.info("Graph service cleaned up")

    def _get_workspace_graph(self, workspace_id: int) -> nx.DiGraph:
        """Get or create graph for workspace.

        Args:
            workspace_id: Workspace ID.

        Returns:
            nx.DiGraph: Workspace graph.
        """
        if workspace_id not in self.graphs:
            self.graphs[workspace_id] = nx.DiGraph()
        return self.graphs[workspace_id]

    async def build_relationships(
        self, memory_id: int, content: str, workspace_id: int
    ) -> list[dict]:
        """Build relationships for a memory.

        Args:
            memory_id: Memory ID.
            content: Memory content.
            workspace_id: Workspace ID.

        Returns:
            list[dict]: List of identified relationships.
        """
        try:
            graph = self._get_workspace_graph(workspace_id)

            # Add node
            graph.add_node(memory_id, content=content)

            # In a real implementation, this would:
            # - Analyze content for semantic relationships
            # - Query existing memories for related content
            # - Create edges based on similarity/relevance
            relationships = []

            logger.debug(
                "Relationships built",
                extra={"memory_id": memory_id, "relationship_count": len(relationships)},
            )

            return relationships

        except Exception as e:
            logger.exception(
                "Error building relationships",
                extra={"memory_id": memory_id, "error": str(e)},
            )
            raise

    async def find_related_memories(
        self, memory_id: int, workspace_id: int, limit: int = 10
    ) -> list[int]:
        """Find memories related to a given memory.

        Args:
            memory_id: Memory ID.
            workspace_id: Workspace ID.
            limit: Maximum number of results.

        Returns:
            list[int]: IDs of related memories.
        """
        try:
            graph = self._get_workspace_graph(workspace_id)

            if memory_id not in graph:
                return []

            # Get neighbors (related memories)
            successors = list(graph.successors(memory_id))
            predecessors = list(graph.predecessors(memory_id))
            related = list(set(successors + predecessors))[:limit]

            logger.debug(
                "Related memories found",
                extra={"memory_id": memory_id, "count": len(related)},
            )

            return related

        except Exception as e:
            logger.exception(
                "Error finding related memories",
                extra={"memory_id": memory_id, "error": str(e)},
            )
            return []

    async def update_relationships_after_repair(
        self, memory_id: int, repair_result: dict, workspace_id: int
    ) -> None:
        """Update graph relationships after a memory repair.

        Args:
            memory_id: Memory ID.
            repair_result: Result of repair operation.
            workspace_id: Workspace ID.
        """
        try:
            graph = self._get_workspace_graph(workspace_id)

            # Update node metadata with repair result
            if memory_id in graph:
                if "repair_result" not in graph.nodes[memory_id]:
                    graph.nodes[memory_id]["repair_result"] = repair_result
                else:
                    graph.nodes[memory_id]["repair_result"].update(repair_result)

            logger.debug(
                "Graph relationships updated after repair",
                extra={"memory_id": memory_id},
            )

        except Exception as e:
            logger.exception(
                "Error updating relationships after repair",
                extra={"memory_id": memory_id, "error": str(e)},
            )

    async def remove_node(self, memory_id: int, workspace_id: int) -> None:
        """Remove a memory node from the graph.

        Args:
            memory_id: Memory ID.
            workspace_id: Workspace ID.
        """
        try:
            graph = self._get_workspace_graph(workspace_id)

            if memory_id in graph:
                graph.remove_node(memory_id)
                logger.debug(
                    "Memory node removed from graph",
                    extra={"memory_id": memory_id},
                )

        except Exception as e:
            logger.exception(
                "Error removing node from graph",
                extra={"memory_id": memory_id, "error": str(e)},
            )

    async def get_path(
        self, source_id: int, target_id: int, workspace_id: int
    ) -> Optional[list[int]]:
        """Get path between two memories in the graph.

        Args:
            source_id: Source memory ID.
            target_id: Target memory ID.
            workspace_id: Workspace ID.

        Returns:
            list[int] or None: Path between memories, or None if no path exists.
        """
        try:
            graph = self._get_workspace_graph(workspace_id)

            if source_id not in graph or target_id not in graph:
                return None

            try:
                path = nx.shortest_path(graph, source_id, target_id)
                return path
            except nx.NetworkXNoPath:
                return None

        except Exception as e:
            logger.exception(
                "Error finding path in graph",
                extra={"source_id": source_id, "target_id": target_id, "error": str(e)},
            )
            return None


# Global graph service instance
graph_service = GraphService()
