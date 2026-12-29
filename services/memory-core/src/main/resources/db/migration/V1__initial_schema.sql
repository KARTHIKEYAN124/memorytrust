/*
 * MemoryTrust PostgreSQL Database Schema
 *
 * This Flyway migration creates the complete database schema for MemoryTrust,
 * a comprehensive memory management system with trust assessment, verification,
 * and multi-tenant support.
 *
 * Version: 1.0.0
 * Created: 2024
 * Database: PostgreSQL 14+
 */

-- ============================================================================
-- EXTENSIONS
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgvector";


-- ============================================================================
-- ENUMS AND TYPES
-- ============================================================================

-- Memory type enumeration
CREATE TYPE memory_type AS ENUM (
    'EPISODIC',      -- Specific event or interaction
    'SEMANTIC',      -- General knowledge or facts
    'PROCEDURAL',    -- How-to or process information
    'DECLARATIVE',   -- Factual assertions
    'CONTEXTUAL',    -- Background or situational information
    'DERIVED'        -- Computed or inferred memory
);

-- Memory source type enumeration
CREATE TYPE memory_source_type AS ENUM (
    'CONVERSATION',
    'USER_INPUT',
    'DOCUMENT_ANALYSIS',
    'KNOWLEDGE_BASE',
    'INFERENCE',
    'EXTERNAL_API',
    'AGENT_DISCOVERY',
    'USER_FEEDBACK',
    'SYSTEM_LOG'
);

-- Memory status enumeration
CREATE TYPE memory_status AS ENUM (
    'ACTIVE',           -- Memory is in active use
    'ARCHIVED',         -- Memory archived but accessible
    'QUARANTINED',      -- Under review due to trust issues
    'EXPIRED',          -- Exceeded retention period
    'SUPERSEDED',       -- Replaced by newer version
    'DELETED',          -- Marked for deletion
    'RECOVERING'        -- In repair/recovery process
);

-- Role type enumeration
CREATE TYPE role_type AS ENUM (
    'ADMIN',
    'OWNER',
    'MANAGER',
    'MEMBER',
    'VIEWER',
    'CUSTOM'
);

-- Permission action enumeration
CREATE TYPE permission_action AS ENUM (
    'CREATE',
    'READ',
    'UPDATE',
    'DELETE',
    'RESTORE',
    'VERIFY',
    'REPAIR',
    'QUARANTINE',
    'SHARE',
    'ADMIN'
);

-- Verification status enumeration
CREATE TYPE verification_status AS ENUM (
    'PENDING',
    'IN_PROGRESS',
    'VERIFIED',
    'FAILED',
    'INCONCLUSIVE',
    'EXPIRED'
);

-- Trust level enumeration
CREATE TYPE trust_level AS ENUM (
    'CRITICAL',
    'HIGH',
    'MEDIUM',
    'LOW',
    'UNTRUSTED'
);

-- Sensitivity level enumeration
CREATE TYPE sensitivity_level AS ENUM (
    'PUBLIC',
    'INTERNAL',
    'CONFIDENTIAL',
    'RESTRICTED',
    'SECRET'
);

-- Incident type enumeration
CREATE TYPE incident_type AS ENUM (
    'UNAUTHORIZED_ACCESS',
    'DATA_CORRUPTION',
    'INJECTION_ATTEMPT',
    'POLICY_VIOLATION',
    'TRUST_ANOMALY',
    'VERIFICATION_FAILURE',
    'DELETION_ANOMALY',
    'OTHER'
);

-- Review status enumeration
CREATE TYPE review_status AS ENUM (
    'PENDING',
    'IN_PROGRESS',
    'APPROVED',
    'REJECTED',
    'ESCALATED'
);


-- ============================================================================
-- CORE TABLES
-- ============================================================================

-- Organizations: Top-level tenant container
CREATE TABLE organizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    slug VARCHAR(100) UNIQUE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_organizations_slug ON organizations(slug);
CREATE INDEX idx_organizations_active ON organizations(is_active);
CREATE INDEX idx_organizations_created_at ON organizations(created_at);


-- Users: System users
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255),
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb,
    CONSTRAINT uk_users_email_org UNIQUE (email, organization_id)
);

CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_organization_id ON users(organization_id);
CREATE INDEX idx_users_active ON users(is_active);
CREATE INDEX idx_users_created_at ON users(created_at);


-- Workspaces: Team workspaces within organization
CREATE TABLE workspaces (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    slug VARCHAR(100) NOT NULL,
    created_by_user_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    metadata JSONB DEFAULT '{}'::jsonb,
    CONSTRAINT uk_workspaces_slug_org UNIQUE (slug, organization_id)
);

CREATE INDEX idx_workspaces_organization_id ON workspaces(organization_id);
CREATE INDEX idx_workspaces_active ON workspaces(is_active);
CREATE INDEX idx_workspaces_created_at ON workspaces(created_at);


-- Workspace Members: Team membership
CREATE TABLE workspace_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id),
    role_type role_type NOT NULL DEFAULT 'MEMBER',
    joined_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_workspace_members UNIQUE (workspace_id, user_id)
);

CREATE INDEX idx_workspace_members_workspace_id ON workspace_members(workspace_id);
CREATE INDEX idx_workspace_members_user_id ON workspace_members(user_id);
CREATE INDEX idx_workspace_members_active ON workspace_members(is_active);


-- Roles: Access control roles
CREATE TABLE roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    name VARCHAR(100) NOT NULL,
    description TEXT,
    role_type role_type NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_roles_name_org UNIQUE (name, organization_id)
);

CREATE INDEX idx_roles_organization_id ON roles(organization_id);
CREATE INDEX idx_roles_active ON roles(is_active);


-- Permissions: Fine-grained access control
CREATE TABLE permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    action permission_action NOT NULL,
    resource VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_permissions UNIQUE (role_id, action, resource)
);

CREATE INDEX idx_permissions_role_id ON permissions(role_id);
CREATE INDEX idx_permissions_action ON permissions(action);


-- ============================================================================
-- AGENT TABLES
-- ============================================================================

-- Agents: AI agents or integrations
CREATE TABLE agents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    workspace_id UUID NOT NULL REFERENCES workspaces(id),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    agent_type VARCHAR(100) NOT NULL,
    created_by_user_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_agents_organization_id ON agents(organization_id);
CREATE INDEX idx_agents_workspace_id ON agents(workspace_id);
CREATE INDEX idx_agents_active ON agents(is_active);


-- Agent Credentials: Credentials for agent integrations
CREATE TABLE agent_credentials (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    agent_id UUID NOT NULL REFERENCES agents(id) ON DELETE CASCADE,
    credential_name VARCHAR(255) NOT NULL,
    credential_type VARCHAR(100) NOT NULL,
    encrypted_value TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at TIMESTAMP WITH TIME ZONE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_agent_credentials_agent_id ON agent_credentials(agent_id);


-- ============================================================================
-- MEMORY CORE TABLES
-- ============================================================================

-- Memories: Central memory storage
CREATE TABLE memories (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    workspace_id UUID NOT NULL REFERENCES workspaces(id),
    user_id UUID NOT NULL REFERENCES users(id),
    agent_id UUID REFERENCES agents(id),
    content TEXT NOT NULL,
    memory_type memory_type NOT NULL,
    source_type memory_source_type NOT NULL,
    source_id VARCHAR(255),
    status memory_status NOT NULL DEFAULT 'ACTIVE',
    trust_score DECIMAL(3, 2) CHECK (trust_score >= 0 AND trust_score <= 1),
    confidence_score DECIMAL(3, 2) CHECK (confidence_score >= 0 AND confidence_score <= 1),
    sensitivity sensitivity_level NOT NULL DEFAULT 'INTERNAL',
    version INTEGER NOT NULL DEFAULT 1,
    tags TEXT[] DEFAULT ARRAY[]::TEXT[],
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    observed_at TIMESTAMP WITH TIME ZONE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valid_from TIMESTAMP WITH TIME ZONE,
    valid_until TIMESTAMP WITH TIME ZONE,
    last_verified_at TIMESTAMP WITH TIME ZONE,
    deleted_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb,
    CONSTRAINT uk_memories_tenant UNIQUE (id, tenant_id)
);

CREATE INDEX idx_memories_tenant_id ON memories(tenant_id);
CREATE INDEX idx_memories_workspace_id ON memories(workspace_id);
CREATE INDEX idx_memories_user_id ON memories(user_id);
CREATE INDEX idx_memories_agent_id ON memories(agent_id);
CREATE INDEX idx_memories_status ON memories(status);
CREATE INDEX idx_memories_created_at ON memories(created_at);
CREATE INDEX idx_memories_trust_score ON memories(trust_score);
CREATE INDEX idx_memories_sensitivity ON memories(sensitivity);
CREATE INDEX idx_memories_tags ON memories USING gin(tags);
CREATE INDEX idx_memories_valid_period ON memories(valid_from, valid_until);


-- Memory Versions: Version history for memories
CREATE TABLE memory_versions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL,
    content TEXT NOT NULL,
    changed_by_user_id UUID REFERENCES users(id),
    change_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb,
    CONSTRAINT uk_memory_versions UNIQUE (memory_id, version_number)
);

CREATE INDEX idx_memory_versions_memory_id ON memory_versions(memory_id);
CREATE INDEX idx_memory_versions_created_at ON memory_versions(created_at);


-- Memory Sources: Detailed source information
CREATE TABLE memory_sources (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    source_type memory_source_type NOT NULL,
    source_id VARCHAR(255),
    source_url TEXT,
    source_metadata JSONB DEFAULT '{}'::jsonb,
    extracted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_sources_memory_id ON memory_sources(memory_id);
CREATE INDEX idx_memory_sources_source_type ON memory_sources(source_type);


-- Memory Embeddings: Vector embeddings for semantic search
CREATE TABLE memory_embeddings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL UNIQUE REFERENCES memories(id) ON DELETE CASCADE,
    embedding vector(1536) NOT NULL,
    model_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_embeddings_memory_id ON memory_embeddings(memory_id);
CREATE INDEX idx_memory_embeddings_vector ON memory_embeddings USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);


-- Memory Entities: Named entities extracted from memories
CREATE TABLE memory_entities (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    entity_type VARCHAR(100) NOT NULL,
    entity_value VARCHAR(255) NOT NULL,
    confidence DECIMAL(3, 2) CHECK (confidence >= 0 AND confidence <= 1),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_entities_memory_id ON memory_entities(memory_id);
CREATE INDEX idx_memory_entities_type_value ON memory_entities(entity_type, entity_value);


-- Memory Relationships: Connections between memories
CREATE TABLE memory_relationships (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    target_memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    relationship_type VARCHAR(100) NOT NULL,
    strength DECIMAL(3, 2) CHECK (strength >= 0 AND strength <= 1),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT check_different_memories CHECK (source_memory_id != target_memory_id)
);

CREATE INDEX idx_memory_relationships_source ON memory_relationships(source_memory_id);
CREATE INDEX idx_memory_relationships_target ON memory_relationships(target_memory_id);
CREATE INDEX idx_memory_relationships_type ON memory_relationships(relationship_type);


-- Memory Dependencies: Track memory dependencies and ordering
CREATE TABLE memory_dependencies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dependent_memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    dependency_memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    dependency_type VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT check_different_dependencies CHECK (dependent_memory_id != dependency_memory_id)
);

CREATE INDEX idx_memory_dependencies_dependent ON memory_dependencies(dependent_memory_id);
CREATE INDEX idx_memory_dependencies_dependency ON memory_dependencies(dependency_memory_id);


-- Memory Conflicts: Track conflicting or contradictory memories
CREATE TABLE memory_conflicts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id_1 UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    memory_id_2 UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    conflict_type VARCHAR(100) NOT NULL,
    confidence DECIMAL(3, 2) CHECK (confidence >= 0 AND confidence <= 1),
    resolution_status VARCHAR(50) NOT NULL DEFAULT 'UNRESOLVED',
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT check_different_conflicts CHECK (memory_id_1 < memory_id_2)
);

CREATE INDEX idx_memory_conflicts_memory_id_1 ON memory_conflicts(memory_id_1);
CREATE INDEX idx_memory_conflicts_memory_id_2 ON memory_conflicts(memory_id_2);
CREATE INDEX idx_memory_conflicts_resolution ON memory_conflicts(resolution_status);


-- ============================================================================
-- TRUST AND VERIFICATION TABLES
-- ============================================================================

-- Memory Trust Assessments: Detailed trust analysis
CREATE TABLE memory_trust_assessments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    overall_trust_score DECIMAL(3, 2) CHECK (overall_trust_score >= 0 AND overall_trust_score <= 1),
    source_reliability DECIMAL(3, 2),
    consistency_score DECIMAL(3, 2),
    recency_score DECIMAL(3, 2),
    verification_count INTEGER DEFAULT 0,
    failure_count INTEGER DEFAULT 0,
    assessed_by_user_id UUID REFERENCES users(id),
    assessment_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_trust_assessments_memory_id ON memory_trust_assessments(memory_id);
CREATE INDEX idx_memory_trust_assessments_score ON memory_trust_assessments(overall_trust_score);


-- Memory Verifications: Verification attempts and results
CREATE TABLE memory_verifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    verification_type VARCHAR(100) NOT NULL,
    status verification_status NOT NULL DEFAULT 'PENDING',
    result_summary TEXT,
    result_details JSONB DEFAULT '{}'::jsonb,
    verified_by_user_id UUID REFERENCES users(id),
    verification_confidence DECIMAL(3, 2),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    next_verification_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_memory_verifications_memory_id ON memory_verifications(memory_id);
CREATE INDEX idx_memory_verifications_status ON memory_verifications(status);
CREATE INDEX idx_memory_verifications_created_at ON memory_verifications(created_at);


-- ============================================================================
-- QUARANTINE AND REPAIR TABLES
-- ============================================================================

-- Memory Quarantine: Problematic memories under review
CREATE TABLE memory_quarantine (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL UNIQUE REFERENCES memories(id) ON DELETE CASCADE,
    quarantine_reason TEXT NOT NULL,
    quarantine_severity trust_level NOT NULL,
    quarantined_by_user_id UUID REFERENCES users(id),
    quarantined_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    review_status review_status NOT NULL DEFAULT 'PENDING',
    review_notes TEXT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_memory_quarantine_memory_id ON memory_quarantine(memory_id);
CREATE INDEX idx_memory_quarantine_severity ON memory_quarantine(quarantine_severity);
CREATE INDEX idx_memory_quarantine_review_status ON memory_quarantine(review_status);


-- Memory Repair Jobs: Recovery tasks for corrupted memories
CREATE TABLE memory_repair_jobs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    job_type VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    priority INTEGER NOT NULL DEFAULT 0,
    created_by_user_id UUID REFERENCES users(id),
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_memory_repair_jobs_memory_id ON memory_repair_jobs(memory_id);
CREATE INDEX idx_memory_repair_jobs_status ON memory_repair_jobs(status);
CREATE INDEX idx_memory_repair_jobs_created_at ON memory_repair_jobs(created_at);


-- Memory Repair Actions: Individual repair steps
CREATE TABLE memory_repair_actions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    repair_job_id UUID NOT NULL REFERENCES memory_repair_jobs(id) ON DELETE CASCADE,
    action_type VARCHAR(100) NOT NULL,
    description TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    result TEXT,
    executed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_repair_actions_job_id ON memory_repair_actions(repair_job_id);


-- ============================================================================
-- DELETION AND RETENTION TABLES
-- ============================================================================

-- Memory Deletion Requests: Deletion audit trail
CREATE TABLE memory_deletion_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    requested_by_user_id UUID NOT NULL REFERENCES users(id),
    deletion_reason TEXT NOT NULL,
    request_status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    approved_by_user_id UUID REFERENCES users(id),
    approved_at TIMESTAMP WITH TIME ZONE,
    executed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_memory_deletion_requests_memory_id ON memory_deletion_requests(memory_id);
CREATE INDEX idx_memory_deletion_requests_status ON memory_deletion_requests(request_status);


-- Memory Deletion Evidence: Cryptographic proof of deletion
CREATE TABLE memory_deletion_evidence (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    deletion_request_id UUID NOT NULL REFERENCES memory_deletion_requests(id) ON DELETE CASCADE,
    deletion_hash VARCHAR(255) NOT NULL,
    deletion_timestamp TIMESTAMP WITH TIME ZONE NOT NULL,
    verification_status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    verified_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_deletion_evidence_request_id ON memory_deletion_evidence(deletion_request_id);


-- Memory Retention Policies: Data retention rules
CREATE TABLE memory_retention_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    retention_days INTEGER NOT NULL,
    memory_type memory_type,
    sensitivity sensitivity_level,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_memory_retention_policies_org ON memory_retention_policies(organization_id);
CREATE INDEX idx_memory_retention_policies_default ON memory_retention_policies(is_default);


-- Memory Access Policies: Fine-grained access control
CREATE TABLE memory_access_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    user_id UUID NOT NULL REFERENCES users(id),
    memory_type memory_type,
    sensitivity_level sensitivity_level,
    can_read BOOLEAN NOT NULL DEFAULT FALSE,
    can_write BOOLEAN NOT NULL DEFAULT FALSE,
    can_delete BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_access_policies_org_user ON memory_access_policies(organization_id, user_id);


-- ============================================================================
-- CONVERSATION AND INTERACTION TABLES
-- ============================================================================

-- Conversations: Dialogue sessions
CREATE TABLE conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    workspace_id UUID NOT NULL REFERENCES workspaces(id),
    user_id UUID NOT NULL REFERENCES users(id),
    agent_id UUID REFERENCES agents(id),
    title VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_conversations_tenant_id ON conversations(tenant_id);
CREATE INDEX idx_conversations_workspace_id ON conversations(workspace_id);
CREATE INDEX idx_conversations_user_id ON conversations(user_id);
CREATE INDEX idx_conversations_created_at ON conversations(created_at);


-- Conversation Messages: Individual messages in conversations
CREATE TABLE conversation_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_type VARCHAR(50) NOT NULL,
    sender_id UUID,
    content TEXT NOT NULL,
    message_type VARCHAR(50) NOT NULL DEFAULT 'TEXT',
    metadata JSONB DEFAULT '{}'::jsonb,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_conversation_messages_conversation_id ON conversation_messages(conversation_id);
CREATE INDEX idx_conversation_messages_created_at ON conversation_messages(created_at);


-- Memory Retrieval Logs: Audit trail for memory access
CREATE TABLE memory_retrieval_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    conversation_id UUID REFERENCES conversations(id),
    user_id UUID NOT NULL REFERENCES users(id),
    agent_id UUID REFERENCES agents(id),
    retrieval_type VARCHAR(100) NOT NULL,
    retrieval_context JSONB DEFAULT '{}'::jsonb,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_retrieval_logs_memory_id ON memory_retrieval_logs(memory_id);
CREATE INDEX idx_memory_retrieval_logs_user_id ON memory_retrieval_logs(user_id);
CREATE INDEX idx_memory_retrieval_logs_created_at ON memory_retrieval_logs(created_at);


-- ============================================================================
-- EXECUTION AND MONITORING TABLES
-- ============================================================================

-- Agent Execution Records: Track agent activities
CREATE TABLE agent_execution_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    agent_id UUID NOT NULL REFERENCES agents(id),
    conversation_id UUID REFERENCES conversations(id),
    execution_type VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'RUNNING',
    input_data JSONB DEFAULT '{}'::jsonb,
    output_data JSONB DEFAULT '{}'::jsonb,
    error_message TEXT,
    execution_duration_ms INTEGER,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_agent_execution_records_agent_id ON agent_execution_records(agent_id);
CREATE INDEX idx_agent_execution_records_status ON agent_execution_records(status);
CREATE INDEX idx_agent_execution_records_created_at ON agent_execution_records(created_at);


-- ============================================================================
-- REVIEW AND APPROVAL TABLES
-- ============================================================================

-- Human Review Requests: Items requiring human review
CREATE TABLE human_review_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    memory_id UUID REFERENCES memories(id) ON DELETE CASCADE,
    conversation_id UUID REFERENCES conversations(id) ON DELETE CASCADE,
    review_type VARCHAR(100) NOT NULL,
    priority INTEGER NOT NULL DEFAULT 0,
    status review_status NOT NULL DEFAULT 'PENDING',
    description TEXT,
    requested_by_user_id UUID REFERENCES users(id),
    assigned_to_user_id UUID REFERENCES users(id),
    review_notes TEXT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_human_review_requests_memory_id ON human_review_requests(memory_id);
CREATE INDEX idx_human_review_requests_conversation_id ON human_review_requests(conversation_id);
CREATE INDEX idx_human_review_requests_status ON human_review_requests(status);
CREATE INDEX idx_human_review_requests_assigned_to ON human_review_requests(assigned_to_user_id);


-- ============================================================================
-- SECURITY INCIDENT TABLES
-- ============================================================================

-- Security Incidents: Track security events
CREATE TABLE security_incidents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    incident_type incident_type NOT NULL,
    severity trust_level NOT NULL,
    description TEXT NOT NULL,
    affected_memory_ids UUID[] DEFAULT ARRAY[]::UUID[],
    affected_user_ids UUID[] DEFAULT ARRAY[]::UUID[],
    detected_by_user_id UUID REFERENCES users(id),
    response_notes TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'OPEN',
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_security_incidents_organization_id ON security_incidents(organization_id);
CREATE INDEX idx_security_incidents_severity ON security_incidents(severity);
CREATE INDEX idx_security_incidents_status ON security_incidents(status);
CREATE INDEX idx_security_incidents_created_at ON security_incidents(created_at);


-- Attack Simulations: Security testing results
CREATE TABLE attack_simulations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    simulation_name VARCHAR(255) NOT NULL,
    simulation_type VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    targeted_memory_ids UUID[] DEFAULT ARRAY[]::UUID[],
    test_results JSONB DEFAULT '{}'::jsonb,
    conducted_by_user_id UUID REFERENCES users(id),
    conducted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_attack_simulations_organization_id ON attack_simulations(organization_id);
CREATE INDEX idx_attack_simulations_status ON attack_simulations(status);


-- ============================================================================
-- AUDIT TABLES
-- ============================================================================

-- Audit Events: Comprehensive audit log
CREATE TABLE audit_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    tenant_id UUID NOT NULL,
    actor_user_id UUID REFERENCES users(id),
    entity_type VARCHAR(100) NOT NULL,
    entity_id UUID NOT NULL,
    action VARCHAR(50) NOT NULL,
    old_values JSONB,
    new_values JSONB,
    status VARCHAR(50) NOT NULL DEFAULT 'SUCCESS',
    error_message TEXT,
    ip_address INET,
    user_agent TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_audit_events_organization_id ON audit_events(organization_id);
CREATE INDEX idx_audit_events_tenant_id ON audit_events(tenant_id);
CREATE INDEX idx_audit_events_actor_user_id ON audit_events(actor_user_id);
CREATE INDEX idx_audit_events_entity ON audit_events(entity_type, entity_id);
CREATE INDEX idx_audit_events_created_at ON audit_events(created_at);


-- ============================================================================
-- EVENT SOURCING TABLES
-- ============================================================================

-- Outbox Events: Outgoing events for event sourcing
CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_id UUID NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    event_data JSONB NOT NULL,
    is_published BOOLEAN NOT NULL DEFAULT FALSE,
    published_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_outbox_events_aggregate ON outbox_events(aggregate_type, aggregate_id);
CREATE INDEX idx_outbox_events_published ON outbox_events(is_published, created_at);


-- Inbox Events: Incoming events for event sourcing
CREATE TABLE inbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_type VARCHAR(100) NOT NULL,
    event_data JSONB NOT NULL,
    source_system VARCHAR(100),
    is_processed BOOLEAN NOT NULL DEFAULT FALSE,
    processed_at TIMESTAMP WITH TIME ZONE,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_inbox_events_event_type ON inbox_events(event_type);
CREATE INDEX idx_inbox_events_processed ON inbox_events(is_processed, created_at);


-- ============================================================================
-- EVALUATION TABLES
-- ============================================================================

-- Evaluation Datasets: Collections for testing and validation
CREATE TABLE evaluation_datasets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    dataset_type VARCHAR(100) NOT NULL,
    created_by_user_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_evaluation_datasets_organization_id ON evaluation_datasets(organization_id);


-- Evaluation Cases: Individual test cases
CREATE TABLE evaluation_cases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dataset_id UUID NOT NULL REFERENCES evaluation_datasets(id) ON DELETE CASCADE,
    input_data JSONB NOT NULL,
    expected_output JSONB NOT NULL,
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_evaluation_cases_dataset_id ON evaluation_cases(dataset_id);


-- Evaluation Runs: Evaluation execution records
CREATE TABLE evaluation_runs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dataset_id UUID NOT NULL REFERENCES evaluation_datasets(id),
    model_name VARCHAR(255) NOT NULL,
    configuration JSONB DEFAULT '{}'::jsonb,
    status VARCHAR(50) NOT NULL DEFAULT 'RUNNING',
    total_cases INTEGER,
    passed_cases INTEGER,
    failed_cases INTEGER,
    executed_by_user_id UUID REFERENCES users(id),
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_evaluation_runs_dataset_id ON evaluation_runs(dataset_id);
CREATE INDEX idx_evaluation_runs_status ON evaluation_runs(status);


-- Evaluation Results: Individual test results
CREATE TABLE evaluation_results (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    evaluation_run_id UUID NOT NULL REFERENCES evaluation_runs(id) ON DELETE CASCADE,
    evaluation_case_id UUID NOT NULL REFERENCES evaluation_cases(id),
    actual_output JSONB,
    passed BOOLEAN,
    error_message TEXT,
    execution_time_ms INTEGER,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_evaluation_results_run_id ON evaluation_results(evaluation_run_id);
CREATE INDEX idx_evaluation_results_case_id ON evaluation_results(evaluation_case_id);


-- ============================================================================
-- MODEL CONFIGURATION TABLES
-- ============================================================================

-- Model Configurations: AI model settings
CREATE TABLE model_configurations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    model_name VARCHAR(255) NOT NULL,
    model_version VARCHAR(100),
    model_type VARCHAR(100) NOT NULL,
    provider VARCHAR(100),
    configuration JSONB NOT NULL DEFAULT '{}'::jsonb,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb
);

CREATE INDEX idx_model_configurations_organization_id ON model_configurations(organization_id);
CREATE INDEX idx_model_configurations_active ON model_configurations(is_active);
CREATE INDEX idx_model_configurations_default ON model_configurations(is_default);


-- ============================================================================
-- ROW-LEVEL SECURITY (RLS) SETUP
-- ============================================================================

-- Enable RLS on tenant-sensitive tables
ALTER TABLE memories ENABLE ROW LEVEL SECURITY;
ALTER TABLE conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE memory_retrieval_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE security_incidents ENABLE ROW LEVEL SECURITY;
ALTER TABLE human_review_requests ENABLE ROW LEVEL SECURITY;

-- RLS Policy for memories: Users can only see memories from their workspaces
CREATE POLICY memories_isolation ON memories
    USING (workspace_id IN (
        SELECT id FROM workspaces
        WHERE organization_id IN (
            SELECT organization_id FROM workspace_members
            WHERE user_id = current_user_id()
        )
    ));

-- RLS Policy for conversations: Users can only see their own conversations
CREATE POLICY conversations_isolation ON conversations
    USING (user_id = current_user_id()
        OR workspace_id IN (
            SELECT id FROM workspaces
            WHERE organization_id IN (
                SELECT organization_id FROM workspace_members
                WHERE user_id = current_user_id()
            )
        ));

-- RLS Policy for audit_events: Users can only see events from their organization
CREATE POLICY audit_events_isolation ON audit_events
    USING (organization_id IN (
        SELECT organization_id FROM workspace_members
        WHERE user_id = current_user_id()
    ));


-- ============================================================================
-- VIEWS FOR COMMON QUERIES
-- ============================================================================

-- Active Memories View
CREATE VIEW active_memories AS
SELECT
    m.id,
    m.tenant_id,
    m.workspace_id,
    m.user_id,
    m.agent_id,
    m.content,
    m.memory_type,
    m.source_type,
    m.trust_score,
    m.confidence_score,
    m.sensitivity,
    m.created_at,
    m.updated_at,
    m.valid_from,
    m.valid_until
FROM memories m
WHERE m.status = 'ACTIVE'
    AND (m.valid_until IS NULL OR m.valid_until > CURRENT_TIMESTAMP)
    AND m.deleted_at IS NULL;

-- Quarantined Memories View
CREATE VIEW quarantined_memories AS
SELECT
    m.id,
    m.workspace_id,
    m.user_id,
    m.content,
    m.memory_type,
    m.trust_score,
    mq.quarantine_reason,
    mq.quarantine_severity,
    mq.review_status,
    mq.quarantined_at
FROM memories m
INNER JOIN memory_quarantine mq ON m.id = mq.memory_id
WHERE m.status = 'QUARANTINED'
    AND m.deleted_at IS NULL;

-- Expired Memories View
CREATE VIEW expired_memories AS
SELECT
    m.id,
    m.workspace_id,
    m.user_id,
    m.created_at,
    m.valid_until,
    AGE(CURRENT_TIMESTAMP, m.valid_until) AS expiration_age
FROM memories m
WHERE m.valid_until IS NOT NULL
    AND m.valid_until <= CURRENT_TIMESTAMP
    AND m.status NOT IN ('DELETED', 'EXPIRED')
    AND m.deleted_at IS NULL;

-- Memory Trust Summary View
CREATE VIEW memory_trust_summary AS
SELECT
    m.id,
    m.workspace_id,
    COUNT(*) OVER (PARTITION BY m.id) AS total_verifications,
    mta.overall_trust_score,
    mta.source_reliability,
    mta.consistency_score,
    mta.recency_score,
    CASE
        WHEN mta.overall_trust_score >= 0.8 THEN 'HIGH'
        WHEN mta.overall_trust_score >= 0.6 THEN 'MEDIUM'
        WHEN mta.overall_trust_score >= 0.4 THEN 'LOW'
        ELSE 'CRITICAL'
    END AS trust_level,
    mta.updated_at
FROM memories m
LEFT JOIN memory_trust_assessments mta ON m.id = mta.memory_id
WHERE m.deleted_at IS NULL;

-- Conflicting Memories View
CREATE VIEW conflicting_memories AS
SELECT
    mc.id,
    mc.memory_id_1,
    mc.memory_id_2,
    mc.conflict_type,
    mc.confidence,
    mc.resolution_status,
    m1.content AS memory_1_content,
    m2.content AS memory_2_content
FROM memory_conflicts mc
INNER JOIN memories m1 ON mc.memory_id_1 = m1.id
INNER JOIN memories m2 ON mc.memory_id_2 = m2.id
WHERE mc.resolution_status = 'UNRESOLVED'
    AND m1.deleted_at IS NULL
    AND m2.deleted_at IS NULL;

-- Memory Retrieval Audit View
CREATE VIEW memory_retrieval_audit AS
SELECT
    mrl.memory_id,
    COUNT(*) AS retrieval_count,
    MAX(mrl.created_at) AS last_retrieved,
    COUNT(DISTINCT mrl.user_id) AS unique_users,
    COUNT(DISTINCT mrl.agent_id) AS unique_agents
FROM memory_retrieval_logs mrl
GROUP BY mrl.memory_id;

-- Pending Reviews View
CREATE VIEW pending_human_reviews AS
SELECT
    hrr.id,
    hrr.review_type,
    hrr.priority,
    hrr.memory_id,
    hrr.conversation_id,
    hrr.requested_by_user_id,
    hrr.assigned_to_user_id,
    hrr.created_at,
    AGE(CURRENT_TIMESTAMP, hrr.created_at) AS pending_duration
FROM human_review_requests hrr
WHERE hrr.status IN ('PENDING', 'IN_PROGRESS')
ORDER BY hrr.priority DESC, hrr.created_at ASC;

-- Recent Security Incidents View
CREATE VIEW recent_security_incidents AS
SELECT
    si.id,
    si.organization_id,
    si.incident_type,
    si.severity,
    si.description,
    si.status,
    si.created_at,
    AGE(CURRENT_TIMESTAMP, si.created_at) AS incident_age
FROM security_incidents si
WHERE si.created_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
ORDER BY si.created_at DESC;

-- Agent Activity Summary View
CREATE VIEW agent_activity_summary AS
SELECT
    aer.agent_id,
    COUNT(*) AS total_executions,
    SUM(CASE WHEN aer.status = 'COMPLETED' THEN 1 ELSE 0 END) AS successful_executions,
    SUM(CASE WHEN aer.status = 'FAILED' THEN 1 ELSE 0 END) AS failed_executions,
    AVG(aer.execution_duration_ms) AS avg_execution_duration_ms,
    MAX(aer.created_at) AS last_execution
FROM agent_execution_records aer
WHERE aer.created_at >= CURRENT_TIMESTAMP - INTERVAL '7 days'
GROUP BY aer.agent_id;

-- Workspace Memory Statistics View
CREATE VIEW workspace_memory_stats AS
SELECT
    w.id AS workspace_id,
    w.name AS workspace_name,
    COUNT(m.id) AS total_memories,
    COUNT(CASE WHEN m.status = 'ACTIVE' THEN 1 END) AS active_memories,
    COUNT(CASE WHEN m.status = 'QUARANTINED' THEN 1 END) AS quarantined_memories,
    COUNT(CASE WHEN m.status = 'ARCHIVED' THEN 1 END) AS archived_memories,
    AVG(m.trust_score) AS avg_trust_score,
    AVG(m.confidence_score) AS avg_confidence_score,
    MAX(m.created_at) AS last_memory_created
FROM workspaces w
LEFT JOIN memories m ON w.id = m.workspace_id AND m.deleted_at IS NULL
GROUP BY w.id, w.name;


-- ============================================================================
-- HELPER FUNCTIONS
-- ============================================================================

-- Function to get current user ID from session
CREATE OR REPLACE FUNCTION current_user_id()
RETURNS UUID AS $$
  SELECT COALESCE(
    current_setting('app.current_user_id', true)::UUID,
    NULL::UUID
  );
$$ LANGUAGE SQL STABLE;

-- Function to calculate memory trust level
CREATE OR REPLACE FUNCTION calculate_trust_level(score DECIMAL)
RETURNS VARCHAR AS $$
BEGIN
  CASE
    WHEN score >= 0.8 THEN RETURN 'HIGH';
    WHEN score >= 0.6 THEN RETURN 'MEDIUM';
    WHEN score >= 0.4 THEN RETURN 'LOW';
    ELSE RETURN 'CRITICAL';
  END CASE;
END;
$$ LANGUAGE plpgsql;

-- Function to update memory status based on validity
CREATE OR REPLACE FUNCTION update_memory_status_on_expiry()
RETURNS TRIGGER AS $$
BEGIN
  IF NEW.valid_until IS NOT NULL AND NEW.valid_until <= CURRENT_TIMESTAMP THEN
    NEW.status := 'EXPIRED';
  END IF;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Trigger to update memory status on modification
CREATE TRIGGER trigger_memory_status_on_expiry
BEFORE INSERT OR UPDATE ON memories
FOR EACH ROW
EXECUTE FUNCTION update_memory_status_on_expiry();

-- Function to update updated_at timestamp
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
  NEW.updated_at := CURRENT_TIMESTAMP;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Triggers for updated_at columns
CREATE TRIGGER trigger_organizations_updated_at BEFORE UPDATE ON organizations
FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trigger_users_updated_at BEFORE UPDATE ON users
FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trigger_workspaces_updated_at BEFORE UPDATE ON workspaces
FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trigger_memories_updated_at BEFORE UPDATE ON memories
FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trigger_memory_trust_assessments_updated_at BEFORE UPDATE ON memory_trust_assessments
FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();


-- ============================================================================
-- INDEXES FOR PERFORMANCE OPTIMIZATION
-- ============================================================================

-- Composite indexes for common query patterns
CREATE INDEX idx_memories_workspace_status_trust ON memories(workspace_id, status, trust_score);
CREATE INDEX idx_memories_user_created_at ON memories(user_id, created_at DESC);
CREATE INDEX idx_memory_verifications_memory_status ON memory_verifications(memory_id, status);
CREATE INDEX idx_conversation_messages_conversation_created ON conversation_messages(conversation_id, created_at DESC);
CREATE INDEX idx_audit_events_org_created_at ON audit_events(organization_id, created_at DESC);
CREATE INDEX idx_security_incidents_org_severity ON security_incidents(organization_id, severity);

-- Partial indexes for active records
CREATE INDEX idx_memories_active ON memories(id) WHERE status = 'ACTIVE' AND deleted_at IS NULL;
CREATE INDEX idx_workspaces_active_org ON workspaces(organization_id) WHERE is_active = TRUE AND deleted_at IS NULL;
CREATE INDEX idx_users_active_org ON users(organization_id) WHERE is_active = TRUE AND deleted_at IS NULL;
CREATE INDEX idx_human_review_requests_pending ON human_review_requests(id) WHERE status IN ('PENDING', 'IN_PROGRESS');


-- ============================================================================
-- SCHEMA DOCUMENTATION
-- ============================================================================

COMMENT ON SCHEMA public IS 'MemoryTrust - Comprehensive memory management system with trust assessment and verification';

COMMENT ON TABLE memories IS 'Central storage for all memories with trust scores, verification status, and validity tracking';

COMMENT ON TABLE memory_embeddings IS 'Vector embeddings for semantic search using pgvector extension (1536-dim vectors)';

COMMENT ON TABLE memory_trust_assessments IS 'Detailed trust analysis including source reliability, consistency, and recency scores';

COMMENT ON TABLE memory_verifications IS 'Verification attempts and results tracking for trust validation';

COMMENT ON TABLE memory_quarantine IS 'Problematic memories under review due to trust or integrity issues';

COMMENT ON TABLE security_incidents IS 'Security event tracking for anomaly detection and incident response';

COMMENT ON TABLE audit_events IS 'Comprehensive audit log for compliance and forensic analysis';

COMMENT ON TABLE conversations IS 'User-agent conversation sessions for memory context and retrieval';

COMMENT ON TABLE agent_execution_records IS 'Agent activity logging for monitoring and performance analysis';

COMMENT ON COLUMN memories.trust_score IS 'Overall trust score (0.0-1.0) based on verification and consistency';

COMMENT ON COLUMN memories.confidence_score IS 'Confidence in memory accuracy (0.0-1.0) based on source reliability';

COMMENT ON COLUMN memory_embeddings.embedding IS 'Vector embedding for semantic similarity search using cosine distance';

COMMENT ON COLUMN organizations.deleted_at IS 'Soft delete timestamp - NULL means active record';

COMMENT ON COLUMN users.deleted_at IS 'Soft delete timestamp - NULL means active record';

COMMENT ON COLUMN workspaces.deleted_at IS 'Soft delete timestamp - NULL means active record';

