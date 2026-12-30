-- Enable pgvector extension
CREATE EXTENSION IF NOT EXISTS vector;

-- Users table
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(255) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(500) NOT NULL,
    first_name VARCHAR(255),
    last_name VARCHAR(255),
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    role VARCHAR(50) NOT NULL DEFAULT 'USER',
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    last_login_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP,
    version BIGINT DEFAULT 0
);

CREATE INDEX idx_user_email ON users(email);
CREATE INDEX idx_user_username ON users(username);
CREATE INDEX idx_user_created_at ON users(created_at);

-- Organizations table
CREATE TABLE organizations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    description VARCHAR(1000),
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    max_memories BIGINT NOT NULL DEFAULT 1000000,
    max_workspaces BIGINT NOT NULL DEFAULT 100,
    max_users_per_workspace BIGINT NOT NULL DEFAULT 1000,
    retention_days INTEGER NOT NULL DEFAULT 365,
    quarantine_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    provenance_tracking_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP,
    version BIGINT DEFAULT 0
);

CREATE INDEX idx_org_slug ON organizations(slug);
CREATE INDEX idx_org_created_at ON organizations(created_at);

-- Workspaces table
CREATE TABLE workspaces (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    organization_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    total_memories BIGINT NOT NULL DEFAULT 0,
    total_active_memories BIGINT NOT NULL DEFAULT 0,
    total_quarantined_memories BIGINT NOT NULL DEFAULT 0,
    vector_search_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    semantic_deduplication_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    deduplication_threshold INTEGER NOT NULL DEFAULT 85,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP,
    version BIGINT DEFAULT 0,
    FOREIGN KEY (organization_id) REFERENCES organizations(id),
    UNIQUE(organization_id, slug)
);

CREATE INDEX idx_ws_slug ON workspaces(slug);
CREATE INDEX idx_ws_organization ON workspaces(organization_id);
CREATE INDEX idx_ws_created_at ON workspaces(created_at);

-- User-Organization Association
CREATE TABLE user_organizations (
    user_id BIGINT NOT NULL,
    organization_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, organization_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (organization_id) REFERENCES organizations(id)
);

-- User-Workspace Association
CREATE TABLE user_workspaces (
    user_id BIGINT NOT NULL,
    workspace_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, workspace_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id)
);

-- Workspace Agents
CREATE TABLE workspace_agents (
    workspace_id BIGINT NOT NULL,
    agent_id VARCHAR(255) NOT NULL,
    PRIMARY KEY (workspace_id, agent_id),
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id)
);

-- Memories table
CREATE TABLE memories (
    id BIGSERIAL PRIMARY KEY,
    external_id VARCHAR(100) NOT NULL,
    workspace_id BIGINT NOT NULL,
    agent_id VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    content_hash VARCHAR(500) NOT NULL,
    summary TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'CANDIDATE',
    category VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    trust_level VARCHAR(50) NOT NULL DEFAULT 'UNVERIFIED',
    trust_score FLOAT NOT NULL DEFAULT 0.0,
    embedding vector(1536),
    source_context VARCHAR(2000),
    source_agent VARCHAR(500),
    source_timestamp VARCHAR(500),
    expires_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP,
    version BIGINT DEFAULT 0,
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id),
    UNIQUE(workspace_id, external_id)
);

CREATE INDEX idx_memory_workspace ON memories(workspace_id);
CREATE INDEX idx_memory_agent ON memories(agent_id);
CREATE INDEX idx_memory_status ON memories(status);
CREATE INDEX idx_memory_created_at ON memories(created_at);
CREATE INDEX idx_memory_expires_at ON memories(expires_at);
CREATE INDEX idx_memory_content_hash ON memories(content_hash);

-- Memory Tags
CREATE TABLE memory_tags (
    memory_id BIGINT NOT NULL,
    tag VARCHAR(255) NOT NULL,
    PRIMARY KEY (memory_id, tag),
    FOREIGN KEY (memory_id) REFERENCES memories(id)
);

-- Memory Metadata
CREATE TABLE memory_metadata (
    memory_id BIGINT NOT NULL,
    metadata_key VARCHAR(255) NOT NULL,
    metadata_value TEXT,
    PRIMARY KEY (memory_id, metadata_key),
    FOREIGN KEY (memory_id) REFERENCES memories(id)
);

-- Memory Versions
CREATE TABLE memory_versions (
    id BIGSERIAL PRIMARY KEY,
    memory_id BIGINT NOT NULL,
    version_number INTEGER NOT NULL,
    content TEXT NOT NULL,
    content_hash VARCHAR(500) NOT NULL,
    change_reason TEXT,
    changed_by VARCHAR(255),
    change_type VARCHAR(50) NOT NULL,
    previous_content TEXT,
    previous_hash VARCHAR(500),
    is_current_version BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (memory_id) REFERENCES memories(id),
    UNIQUE(memory_id, version_number)
);

CREATE INDEX idx_mv_memory ON memory_versions(memory_id);
CREATE INDEX idx_mv_created_at ON memory_versions(created_at);

-- Memory Trust Assessments
CREATE TABLE memory_trust_assessments (
    id BIGSERIAL PRIMARY KEY,
    memory_id BIGINT NOT NULL,
    assessor VARCHAR(255) NOT NULL,
    type VARCHAR(50) NOT NULL,
    trust_score FLOAT NOT NULL,
    trust_level VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    reasoning TEXT,
    evidence TEXT,
    is_rejected BOOLEAN NOT NULL DEFAULT FALSE,
    rejection_reason TEXT,
    is_final BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP,
    FOREIGN KEY (memory_id) REFERENCES memories(id)
);

CREATE INDEX idx_mta_memory ON memory_trust_assessments(memory_id);
CREATE INDEX idx_mta_assessor ON memory_trust_assessments(assessor);
CREATE INDEX idx_mta_created_at ON memory_trust_assessments(created_at);

-- Trust Assessment Factors
CREATE TABLE trust_assessment_factors (
    assessment_id BIGINT NOT NULL,
    factor VARCHAR(255) NOT NULL,
    score FLOAT NOT NULL,
    PRIMARY KEY (assessment_id, factor),
    FOREIGN KEY (assessment_id) REFERENCES memory_trust_assessments(id)
);

-- Security Incidents
CREATE TABLE security_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(100) NOT NULL UNIQUE,
    memory_id BIGINT,
    workspace_id BIGINT NOT NULL,
    type VARCHAR(50) NOT NULL,
    severity VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'OPEN',
    description TEXT NOT NULL,
    evidence TEXT,
    detection_method TEXT,
    detected_by VARCHAR(255),
    quarantine_applied BOOLEAN NOT NULL DEFAULT FALSE,
    quarantine_started_at TIMESTAMP,
    quarantine_resolved_at TIMESTAMP,
    remediation_steps TEXT,
    remediated_by VARCHAR(500),
    investigation_notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP,
    version BIGINT DEFAULT 0,
    FOREIGN KEY (memory_id) REFERENCES memories(id),
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id)
);

CREATE INDEX idx_si_memory ON security_incidents(memory_id);
CREATE INDEX idx_si_workspace ON security_incidents(workspace_id);
CREATE INDEX idx_si_severity ON security_incidents(severity);
CREATE INDEX idx_si_status ON security_incidents(status);
CREATE INDEX idx_si_created_at ON security_incidents(created_at);

-- Incident Affected Memories
CREATE TABLE incident_affected_memories (
    incident_id BIGINT NOT NULL,
    memory_id BIGINT NOT NULL,
    PRIMARY KEY (incident_id, memory_id),
    FOREIGN KEY (incident_id) REFERENCES security_incidents(id),
    FOREIGN KEY (memory_id) REFERENCES memories(id)
);

-- Provenance Events
CREATE TABLE provenance_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(100) NOT NULL UNIQUE,
    memory_id BIGINT,
    workspace_id BIGINT NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    actor VARCHAR(255),
    actor_type VARCHAR(255),
    action_description TEXT,
    source_context TEXT,
    old_value TEXT,
    new_value TEXT,
    change_hash VARCHAR(100),
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    verification_method VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (memory_id) REFERENCES memories(id),
    FOREIGN KEY (workspace_id) REFERENCES workspaces(id)
);

CREATE INDEX idx_pe_memory ON provenance_events(memory_id);
CREATE INDEX idx_pe_workspace ON provenance_events(workspace_id);
CREATE INDEX idx_pe_event_type ON provenance_events(event_type);
CREATE INDEX idx_pe_created_at ON provenance_events(created_at);

-- Provenance Event Metadata
CREATE TABLE provenance_event_metadata (
    event_id BIGINT NOT NULL,
    metadata_key VARCHAR(255) NOT NULL,
    metadata_value TEXT,
    PRIMARY KEY (event_id, metadata_key),
    FOREIGN KEY (event_id) REFERENCES provenance_events(id)
);

-- Access Tokens
CREATE TABLE access_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(500) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(50) NOT NULL DEFAULT 'PERSONAL',
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    last_used_at TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE INDEX idx_at_token_hash ON access_tokens(token_hash);
CREATE INDEX idx_at_user ON access_tokens(user_id);
CREATE INDEX idx_at_expires_at ON access_tokens(expires_at);
