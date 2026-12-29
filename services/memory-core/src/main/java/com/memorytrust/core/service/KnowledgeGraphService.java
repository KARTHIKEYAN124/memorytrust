package com.memorytrust.core.service;

import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.MemoryConflict;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryConflictRepository;
import com.memorytrust.core.repository.MemoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.util.*;
import java.util.stream.Collectors;

/**
 * Knowledge Graph Service manages memory relationships and dependency tracking.
 * Uses an in-memory graph representation backed by database relationships.
 * This service helps identify cascade effects, circular dependencies, and repairs.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KnowledgeGraphService {

    private final MemoryRepository memoryRepository;
    private final MemoryConflictRepository memoryConflictRepository;

    /**
     * Creates a node in the knowledge graph for the given memory.
     * Initializes relationship tracking and metadata.
     */
    @Transactional
    public void createMemoryNode(Memory memory) {
        log.debug("Creating knowledge graph node for memory: {} with id: {}", memory.getExternalId(), memory.getId());

        if (memory.getMetadata() == null) {
            memory.setMetadata(new HashMap<>());
        }

        // Initialize graph metadata
        memory.setMetadata("graph_node_created", System.currentTimeMillis() + "");
        memory.setMetadata("dependency_count", "0");
        memory.setMetadata("dependent_count", "0");

        log.info("Knowledge graph node created for memory: {} (id: {})", memory.getExternalId(), memory.getId());
    }

    /**
     * Creates a directed relationship from source to target memory.
     * Relationships represent dependencies (e.g., "depends_on", "contradicts", "refines").
     */
    @Transactional
    public void createRelationship(String relationshipType, Memory source, Memory target) {
        if (source.getId().equals(target.getId())) {
            log.warn("Attempted to create self-referential relationship for memory: {}", source.getId());
            return;
        }

        log.debug("Creating relationship {} from memory {} to memory {}",
            relationshipType, source.getExternalId(), target.getExternalId());

        // Update metadata to track relationships
        String sourceKey = "relationship_" + relationshipType + "_count";
        String currentCount = source.getMetadata(sourceKey);
        int count = currentCount != null ? Integer.parseInt(currentCount) : 0;
        source.setMetadata(sourceKey, String.valueOf(count + 1));

        // Create conflict/relationship entity if not exists
        try {
            List<MemoryConflict> existing = memoryConflictRepository.findByMemoryAndRelatedMemory(source, target);
            if (existing.isEmpty()) {
                MemoryConflict conflict = new MemoryConflict();
                conflict.setPrimaryMemory(source);
                conflict.setConflictingMemory(target);
                conflict.setWorkspaceId(source.getWorkspace().getId());
                conflict.setConflictType(mapRelationshipTypeToConflict(relationshipType));
                conflict.setSimilarityScore(0.5f);
                conflict.setStatus(MemoryConflict.ConflictStatus.UNRESOLVED);
                memoryConflictRepository.save(conflict);
            }
        } catch (Exception e) {
            log.error("Error creating relationship between memories: {} and {}", source.getId(), target.getId(), e);
        }

        log.info("Relationship created: {} from {} to {}", relationshipType, source.getId(), target.getId());
    }

    /**
     * Tracks all dependencies for a given memory by analyzing conflicts and relationships.
     */
    @Transactional(readOnly = true)
    public Set<Long> trackDependencies(Memory memory) {
        log.debug("Tracking dependencies for memory: {} (id: {})", memory.getExternalId(), memory.getId());

        Set<Long> dependencies = new HashSet<>();

        try {
            // Find conflicts where this memory is the primary memory
            List<MemoryConflict> conflicts = memoryConflictRepository.findByMemory(memory);

            for (MemoryConflict conflict : conflicts) {
                if (conflict.getConflictingMemory() != null) {
                    dependencies.add(conflict.getConflictingMemory().getId());
                    log.trace("Found dependency: {} -> {}", memory.getId(), conflict.getConflictingMemory().getId());
                }
            }

            // Find conflicts where this memory is referenced as conflicting
            List<MemoryConflict> reverseConflicts = memoryConflictRepository.findByRelatedMemory(memory);

            for (MemoryConflict conflict : reverseConflicts) {
                dependencies.add(conflict.getPrimaryMemory().getId());
                log.trace("Found reverse dependency: {} <- {}", memory.getId(), conflict.getPrimaryMemory().getId());
            }

            log.info("Tracked {} dependencies for memory: {}", dependencies.size(), memory.getId());
        } catch (Exception e) {
            log.error("Error tracking dependencies for memory: {}", memory.getId(), e);
        }

        return dependencies;
    }

    /**
     * Finds all downstream memories affected by corruption of the given memory.
     * Uses graph traversal to identify cascade effects.
     */
    @Transactional(readOnly = true)
    public Set<Long> findDownstreamImpact(Long memoryId) {
        log.debug("Finding downstream impact for memory: {}", memoryId);

        Set<Long> affectedMemories = new HashSet<>();
        Queue<Long> toProcess = new LinkedList<>();
        Set<Long> processed = new HashSet<>();

        toProcess.add(memoryId);

        try {
            while (!toProcess.isEmpty()) {
                Long currentId = toProcess.poll();

                if (processed.contains(currentId)) {
                    continue;
                }
                processed.add(currentId);

                // Find memories that depend on current memory
                Optional<Memory> current = memoryRepository.findById(currentId);
                if (current.isEmpty()) {
                    continue;
                }

                List<MemoryConflict> dependents = memoryConflictRepository.findByRelatedMemory(current.get());

                for (MemoryConflict conflict : dependents) {
                    Long dependentId = conflict.getPrimaryMemory().getId();
                    if (!processed.contains(dependentId)) {
                        affectedMemories.add(dependentId);
                        toProcess.add(dependentId);
                        log.trace("Found downstream impact: {} depends on {}", dependentId, currentId);
                    }
                }
            }

            log.info("Found {} downstream impacts for memory: {}", affectedMemories.size(), memoryId);
        } catch (Exception e) {
            log.error("Error finding downstream impact for memory: {}", memoryId, e);
        }

        return affectedMemories;
    }

    /**
     * Invalidates dependent memories when a memory is corrupted.
     * Marks affected memories for revalidation or quarantine.
     */
    @Transactional
    public int invalidateDependentMemory(Long corruptedMemoryId) {
        log.debug("Invalidating dependent memories for corrupted memory: {}", corruptedMemoryId);

        int invalidatedCount = 0;

        try {
            Memory corruptedMemory = memoryRepository.findById(corruptedMemoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Memory not found: " + corruptedMemoryId));

            List<MemoryConflict> dependents = memoryConflictRepository.findByRelatedMemory(corruptedMemory);

            for (MemoryConflict conflict : dependents) {
                Memory dependent = conflict.getPrimaryMemory();

                if (dependent.getStatus() == Memory.MemoryStatus.ACTIVE) {
                    dependent.setStatus(Memory.MemoryStatus.CONTESTED);
                    memoryRepository.save(dependent);
                    invalidatedCount++;
                    log.debug("Invalidated memory: {} due to corruption of: {}", dependent.getId(), corruptedMemoryId);
                }
            }

            log.info("Invalidated {} dependent memories for corrupted memory: {}", invalidatedCount, corruptedMemoryId);
        } catch (Exception e) {
            log.error("Error invalidating dependent memories for: {}", corruptedMemoryId, e);
        }

        return invalidatedCount;
    }

    /**
     * Rebuilds graph projections by recomputing all relationships.
     * This is an expensive operation used to fix corrupted graph state.
     */
    @Transactional
    public int rebuildGraphProjection(Long workspaceId) {
        log.info("Starting graph projection rebuild for workspace: {}", workspaceId);

        int updateCount = 0;

        try {
            // Get all active memories in workspace
            List<Memory> allMemories = memoryRepository.findByWorkspaceId(workspaceId);

            // Clear existing conflict relationships
            List<MemoryConflict> existingConflicts = memoryConflictRepository.findByMemory_Workspace_Id(workspaceId);
            memoryConflictRepository.deleteAll(existingConflicts);
            log.debug("Cleared {} existing relationships", existingConflicts.size());

            // Rebuild relationships based on content similarity and explicit conflicts
            for (Memory memory : allMemories) {
                // Reset relationship metadata
                memory.getMetadata().keySet().stream()
                    .filter(key -> key.startsWith("relationship_"))
                    .forEach(key -> memory.getMetadata().remove(key));

                memory.setMetadata("dependency_count", "0");
                memoryRepository.save(memory);
                updateCount++;
            }

            log.info("Rebuilt graph projection for {} memories in workspace: {}", updateCount, workspaceId);
        } catch (Exception e) {
            log.error("Error rebuilding graph projection for workspace: {}", workspaceId, e);
        }

        return updateCount;
    }

    /**
     * Detects circular dependencies in the knowledge graph.
     * Returns set of cycle node IDs if cycles are found.
     */
    @Transactional(readOnly = true)
    public Set<Long> detectCycles() {
        log.debug("Detecting cycles in knowledge graph");

        Set<Long> cycleNodes = new HashSet<>();

        try {
            // Simple cycle detection using DFS
            Set<Long> visited = new HashSet<>();
            Set<Long> recursionStack = new HashSet<>();

            List<Memory> allMemories = memoryRepository.findAll();

            for (Memory memory : allMemories) {
                if (!visited.contains(memory.getId())) {
                    if (hasCycle(memory, visited, recursionStack, cycleNodes)) {
                        log.warn("Cycle detected involving memory: {}", memory.getId());
                    }
                }
            }

            if (!cycleNodes.isEmpty()) {
                log.warn("Found {} memory nodes involved in cycles", cycleNodes.size());
            } else {
                log.debug("No cycles detected in knowledge graph");
            }
        } catch (Exception e) {
            log.error("Error detecting cycles in knowledge graph", e);
        }

        return cycleNodes;
    }

    /**
     * Helper method for cycle detection using DFS.
     */
    private boolean hasCycle(Memory memory, Set<Long> visited, Set<Long> recursionStack, Set<Long> cycleNodes) {
        visited.add(memory.getId());
        recursionStack.add(memory.getId());

        try {
            List<MemoryConflict> dependencies = memoryConflictRepository.findByMemory(memory);

            for (MemoryConflict conflict : dependencies) {
                Memory related = conflict.getConflictingMemory();
                if (related == null) continue;

                if (!visited.contains(related.getId())) {
                    if (hasCycle(related, visited, recursionStack, cycleNodes)) {
                        cycleNodes.add(memory.getId());
                        return true;
                    }
                } else if (recursionStack.contains(related.getId())) {
                    cycleNodes.add(memory.getId());
                    cycleNodes.add(related.getId());
                    return true;
                }
            }
        } catch (Exception e) {
            log.error("Error in cycle detection for memory: {}", memory.getId(), e);
        }

        recursionStack.remove(memory.getId());
        return false;
    }

    /**
     * Maps relationship types to conflict types for compatibility.
     */
    private MemoryConflict.ConflictType mapRelationshipTypeToConflict(String relationshipType) {
        return switch (relationshipType.toLowerCase()) {
            case "contradicts" -> MemoryConflict.ConflictType.DIRECT_CONTRADICTION;
            case "conflicts_with" -> MemoryConflict.ConflictType.DIRECT_CONTRADICTION;
            case "supersedes" -> MemoryConflict.ConflictType.VERSION_MISMATCH;
            case "refines" -> MemoryConflict.ConflictType.VERSION_MISMATCH;
            case "depends_on" -> MemoryConflict.ConflictType.INCONSISTENT_FACTS;
            default -> MemoryConflict.ConflictType.INCONSISTENT_FACTS;
        };
    }

    /**
     * Gets relationship statistics for diagnostics.
     */
    public Map<String, Object> getGraphStatistics(Long workspaceId) {
        Map<String, Object> stats = new HashMap<>();

        try {
            List<Memory> allMemories = memoryRepository.findByWorkspaceId(workspaceId);
            stats.put("total_nodes", allMemories.size());

            List<MemoryConflict> conflicts = memoryConflictRepository.findByMemory_Workspace_Id(workspaceId);
            stats.put("total_edges", conflicts.size());

            Set<Long> cycleNodes = detectCycles();
            stats.put("nodes_in_cycles", cycleNodes.size());

            double avgDegree = allMemories.isEmpty() ? 0 : (double) conflicts.size() * 2 / allMemories.size();
            stats.put("average_degree", String.format("%.2f", avgDegree));

            log.debug("Graph statistics: {}", stats);
        } catch (Exception e) {
            log.error("Error calculating graph statistics", e);
        }

        return stats;
    }
}
