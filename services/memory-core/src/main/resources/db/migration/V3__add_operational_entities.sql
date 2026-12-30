-- Complete the operational entities not covered by the initial schema.
CREATE TABLE deletion_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL,
    user_entity_id BIGINT,
    memory_id BIGINT,
    deletion_type VARCHAR(50) NOT NULL,
    workspace_id BIGINT NOT NULL,
    reason TEXT NOT NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    verified_at TIMESTAMP,
    evidence TEXT,
    remaining_limitations TEXT,
    derived_memories_count BIGINT,
    memory_copies_count BIGINT,
    cache_invalidation_status TEXT,
    caches_cleaned BOOLEAN,
    backups_processed BOOLEAN,
    failure_reason TEXT,
    retry_count INTEGER,
    next_retry_at TIMESTAMP,
    FOREIGN KEY (user_entity_id) REFERENCES users(id),
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id)
);
CREATE INDEX idx_deletion_workspace ON deletion_requests(workspace_id);
CREATE INDEX idx_deletion_user_id ON deletion_requests(user_id);
CREATE INDEX idx_deletion_status ON deletion_requests(status);
CREATE INDEX idx_deletion_memory_id ON deletion_requests(memory_id);
CREATE INDEX idx_deletion_created_at ON deletion_requests(created_at);
CREATE INDEX idx_deletion_completed_at ON deletion_requests(completed_at);

CREATE TABLE retention_policies (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    data_type VARCHAR(50) NOT NULL,
    retention_days INTEGER NOT NULL,
    auto_delete BOOLEAN NOT NULL,
    active BOOLEAN NOT NULL,
    deletion_schedule VARCHAR(50) NOT NULL,
    grace_period_days INTEGER,
    requires_approval BOOLEAN,
    description TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_executed_at TIMESTAMP,
    next_execution_at TIMESTAMP,
    execution_log TEXT,
    items_deleted_count BIGINT,
    items_failed_count BIGINT,
    FOREIGN KEY (organization_id) REFERENCES organizations(id)
);
CREATE INDEX idx_retention_org_id ON retention_policies(organization_id);
CREATE INDEX idx_retention_data_type ON retention_policies(data_type);
CREATE INDEX idx_retention_active ON retention_policies(active);

CREATE TABLE review_requests (
    id BIGSERIAL PRIMARY KEY,
    item_id BIGINT NOT NULL,
    item_type VARCHAR(50) NOT NULL,
    workspace_id BIGINT NOT NULL,
    reason TEXT NOT NULL,
    priority VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    reviewer_id BIGINT,
    decision VARCHAR(50),
    decision_reason TEXT,
    evidence_summary TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP,
    assigned_at TIMESTAMP,
    escalation_count INTEGER NOT NULL DEFAULT 0,
    audit_log TEXT,
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id),
    FOREIGN KEY (reviewer_id) REFERENCES users(id)
);
CREATE INDEX idx_review_workspace ON review_requests(workspace_id);
CREATE INDEX idx_review_status ON review_requests(status);
CREATE INDEX idx_review_priority ON review_requests(priority);
CREATE INDEX idx_review_item_id ON review_requests(item_id);
CREATE INDEX idx_review_reviewer_id ON review_requests(reviewer_id);
CREATE INDEX idx_review_created_at ON review_requests(created_at);

CREATE TABLE repair_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(100) NOT NULL UNIQUE,
    memory_id BIGINT NOT NULL,
    workspace_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    strategy VARCHAR(50) NOT NULL,
    original_content TEXT NOT NULL,
    original_content_hash VARCHAR(500) NOT NULL,
    proposed_correction TEXT NOT NULL,
    proposed_hash VARCHAR(500) NOT NULL,
    evidence TEXT,
    reasoning TEXT,
    repair_details TEXT,
    approval_required BOOLEAN DEFAULT FALSE,
    approver_id VARCHAR(255),
    approval_requested_at TIMESTAMP,
    approval_responded_at TIMESTAMP,
    approval_notes TEXT,
    initiated_by VARCHAR(100),
    executed_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    related_version_id BIGINT,
    related_incident_id BIGINT,
    execution_log TEXT,
    dependencies_revalidated_count BIGINT DEFAULT 0,
    version BIGINT DEFAULT 0,
    FOREIGN KEY (memory_id) REFERENCES memories(id),
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id),
    FOREIGN KEY (related_version_id) REFERENCES memory_versions(id),
    FOREIGN KEY (related_incident_id) REFERENCES security_incidents(id)
);
CREATE INDEX idx_rj_memory ON repair_jobs(memory_id);
CREATE INDEX idx_rj_workspace ON repair_jobs(workspace_id);
CREATE INDEX idx_rj_status ON repair_jobs(status);
CREATE INDEX idx_rj_strategy ON repair_jobs(strategy);
CREATE INDEX idx_rj_created_at ON repair_jobs(created_at);

CREATE TABLE memory_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(100) NOT NULL UNIQUE,
    memory_id VARCHAR(100),
    workspace_id VARCHAR(100) NOT NULL,
    user_id VARCHAR(100) NOT NULL,
    action VARCHAR(50) NOT NULL,
    resource_type VARCHAR(50) NOT NULL,
    resource_id VARCHAR(100),
    description TEXT,
    old_value TEXT,
    new_value TEXT,
    ip_address VARCHAR(255),
    user_agent VARCHAR(255),
    status VARCHAR(100),
    error_message TEXT,
    immutable BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0
);
CREATE INDEX idx_audit_memory ON memory_audit_logs(memory_id);
CREATE INDEX idx_audit_workspace ON memory_audit_logs(workspace_id);
CREATE INDEX idx_audit_user ON memory_audit_logs(user_id);
CREATE INDEX idx_audit_action ON memory_audit_logs(action);
CREATE INDEX idx_audit_created_at ON memory_audit_logs(created_at);
CREATE INDEX idx_audit_resource_type ON memory_audit_logs(resource_type);

CREATE TABLE audit_log_metadata (
    log_id BIGINT NOT NULL,
    metadata_key VARCHAR(255) NOT NULL,
    metadata_value TEXT,
    PRIMARY KEY (log_id, metadata_key),
    FOREIGN KEY (log_id) REFERENCES memory_audit_logs(id)
);

CREATE TABLE outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(100) NOT NULL UNIQUE,
    aggregate_id VARCHAR(100) NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload TEXT NOT NULL,
    source_workspace_id VARCHAR(100),
    published BOOLEAN NOT NULL DEFAULT FALSE,
    published_at TIMESTAMP,
    publish_attempts INTEGER DEFAULT 0,
    publish_error VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0
);
CREATE INDEX idx_outbox_published ON outbox_events(published);
CREATE INDEX idx_outbox_created_at ON outbox_events(created_at);
CREATE INDEX idx_outbox_aggregate ON outbox_events(aggregate_id);
CREATE INDEX idx_outbox_event_type ON outbox_events(event_type);

CREATE TABLE outbox_event_metadata (
    event_id BIGINT NOT NULL,
    metadata_key VARCHAR(255) NOT NULL,
    metadata_value TEXT,
    PRIMARY KEY (event_id, metadata_key),
    FOREIGN KEY (event_id) REFERENCES outbox_events(id)
);

CREATE TABLE durable_workflow_jobs (
    id BIGSERIAL PRIMARY KEY,
    workflow_id VARCHAR(100) NOT NULL UNIQUE,
    workspace_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    workflow_type VARCHAR(100) NOT NULL,
    payload TEXT,
    context TEXT,
    result TEXT,
    attempt INTEGER NOT NULL DEFAULT 0,
    max_retries INTEGER NOT NULL DEFAULT 3,
    backoff_multiplier BIGINT NOT NULL DEFAULT 2,
    initial_delay_ms BIGINT NOT NULL DEFAULT 1000,
    dead_letter_reason VARCHAR(255),
    dead_letter_payload TEXT,
    compensation_status VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    next_retry_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0,
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id)
);
CREATE INDEX idx_workflow_status ON durable_workflow_jobs(status);
CREATE INDEX idx_workflow_created_at ON durable_workflow_jobs(created_at);
CREATE INDEX idx_workflow_next_retry ON durable_workflow_jobs(next_retry_at);
CREATE INDEX idx_workflow_workspace ON durable_workflow_jobs(workspace_id);

CREATE TABLE workflow_job_metadata (
    job_id BIGINT NOT NULL,
    metadata_key VARCHAR(255) NOT NULL,
    metadata_value TEXT,
    PRIMARY KEY (job_id, metadata_key),
    FOREIGN KEY (job_id) REFERENCES durable_workflow_jobs(id)
);

CREATE INDEX IF NOT EXISTS idx_memory_nearest_neighbors ON memories USING hnsw (embedding vector_cosine_ops);
