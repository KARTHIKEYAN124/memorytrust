-- Memory Conflicts Table
CREATE TABLE IF NOT EXISTS memory_conflicts (
    id BIGSERIAL PRIMARY KEY,
    primary_memory_id BIGINT NOT NULL,
    conflicting_memory_id BIGINT NOT NULL,
    workspace_id BIGINT NOT NULL,
    conflict_type VARCHAR(50) NOT NULL,
    similarity_score FLOAT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'UNRESOLVED',
    resolution_strategy VARCHAR(50),
    description TEXT,
    analysis_details TEXT,
    detected_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP,
    resolution_rationale VARCHAR(500),
    version BIGINT DEFAULT 0,
    FOREIGN KEY (primary_memory_id) REFERENCES memories(id),
    FOREIGN KEY (conflicting_memory_id) REFERENCES memories(id),
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id),
    UNIQUE(primary_memory_id, conflicting_memory_id)
);

CREATE INDEX idx_conflict_primary_memory ON memory_conflicts(primary_memory_id);
CREATE INDEX idx_conflict_conflicting_memory ON memory_conflicts(conflicting_memory_id);
CREATE INDEX idx_conflict_workspace ON memory_conflicts(workspace_id);
CREATE INDEX idx_conflict_status ON memory_conflicts(status);
CREATE INDEX idx_conflict_created_at ON memory_conflicts(detected_at);
CREATE INDEX idx_conflict_type ON memory_conflicts(conflict_type);
