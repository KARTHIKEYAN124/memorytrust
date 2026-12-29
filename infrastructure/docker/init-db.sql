-- PostgreSQL initialization script for MemoryTrust

-- Create extensions
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgvector";

-- Memory table with pgvector support
CREATE TABLE memories (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    agent_id VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'CANDIDATE',
    trust_level VARCHAR(50) NOT NULL DEFAULT 'UNKNOWN',
    embeddings vector(384),
    tags TEXT[] DEFAULT '{}',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb
);

-- Provenance tracking
CREATE TABLE memory_provenance (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    source_id VARCHAR(255) NOT NULL,
    source_type VARCHAR(100) NOT NULL,
    source_url VARCHAR(2048),
    captured_at TIMESTAMP WITH TIME ZONE NOT NULL,
    captured_by VARCHAR(255) NOT NULL,
    checksum VARCHAR(256) NOT NULL,
    metadata JSONB DEFAULT '{}'::jsonb,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Memory verification history
CREATE TABLE memory_verifications (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    verification_method VARCHAR(100) NOT NULL,
    is_valid BOOLEAN NOT NULL,
    confidence DECIMAL(3, 2) NOT NULL,
    details JSONB DEFAULT '{}'::jsonb,
    verified_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Memory change history
CREATE TABLE memory_history (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    version INTEGER NOT NULL,
    content TEXT NOT NULL,
    status VARCHAR(50) NOT NULL,
    changed_by VARCHAR(255) NOT NULL,
    change_reason VARCHAR(500),
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    previous_version INTEGER,
    metadata JSONB DEFAULT '{}'::jsonb
);

-- Trust assessments
CREATE TABLE memory_trust_assessments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    memory_id UUID NOT NULL UNIQUE REFERENCES memories(id) ON DELETE CASCADE,
    trust_score DECIMAL(4, 3) NOT NULL,
    trust_level VARCHAR(50) NOT NULL,
    factors JSONB DEFAULT '{}'::jsonb,
    verification_results JSONB DEFAULT '[]'::jsonb,
    assessed_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    assessment_valid_until TIMESTAMP WITH TIME ZONE NOT NULL,
    assessment_notes TEXT
);

-- Conflict detection and reporting
CREATE TABLE memory_conflicts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    agent_id VARCHAR(255) NOT NULL,
    memory_ids UUID[] NOT NULL,
    conflict_type VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    severity VARCHAR(50) NOT NULL,
    evidence JSONB DEFAULT '{}'::jsonb,
    suggested_resolution TEXT,
    reported_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP WITH TIME ZONE,
    resolution_method VARCHAR(100),
    metadata JSONB DEFAULT '{}'::jsonb
);

-- Repair requests
CREATE TABLE repair_requests (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    memory_id UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    agent_id VARCHAR(255) NOT NULL,
    repair_type VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    proposed_content TEXT,
    evidence_references TEXT[] DEFAULT '{}',
    priority VARCHAR(50) NOT NULL DEFAULT 'MEDIUM',
    requested_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    result JSONB
);

-- Quarantine records
CREATE TABLE quarantined_memories (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    memory_id UUID NOT NULL UNIQUE REFERENCES memories(id) ON DELETE CASCADE,
    reason VARCHAR(500) NOT NULL,
    quarantine_reason VARCHAR(100) NOT NULL,
    quarantined_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb
);

-- Security incidents
CREATE TABLE security_incidents (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    incident_type VARCHAR(100) NOT NULL,
    severity VARCHAR(50) NOT NULL,
    description TEXT NOT NULL,
    affected_memory_ids UUID[] DEFAULT '{}',
    detected_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP WITH TIME ZONE,
    metadata JSONB DEFAULT '{}'::jsonb
);

-- Indexes for performance
CREATE INDEX idx_memories_agent_id ON memories(agent_id);
CREATE INDEX idx_memories_status ON memories(status);
CREATE INDEX idx_memories_trust_level ON memories(trust_level);
CREATE INDEX idx_memories_created_at ON memories(created_at);
CREATE INDEX idx_memories_expires_at ON memories(expires_at) WHERE expires_at IS NOT NULL;
CREATE INDEX idx_memories_embeddings ON memories USING ivfflat (embeddings vector_cosine_ops);

CREATE INDEX idx_memory_provenance_memory_id ON memory_provenance(memory_id);
CREATE INDEX idx_memory_verifications_memory_id ON memory_verifications(memory_id);
CREATE INDEX idx_memory_history_memory_id ON memory_history(memory_id);
CREATE INDEX idx_memory_conflicts_agent_id ON memory_conflicts(agent_id);
CREATE INDEX idx_repair_requests_memory_id ON repair_requests(memory_id);
CREATE INDEX idx_repair_requests_status ON repair_requests(status);
CREATE INDEX idx_security_incidents_severity ON security_incidents(severity);

-- Grant appropriate permissions
GRANT CONNECT ON DATABASE memorytrust TO memorytrust;
GRANT USAGE ON SCHEMA public TO memorytrust;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO memorytrust;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO memorytrust;
GRANT ALL PRIVILEGES ON ALL FUNCTIONS IN SCHEMA public TO memorytrust;

ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO memorytrust;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO memorytrust;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON FUNCTIONS TO memorytrust;

-- Create triggers for updated_at timestamp
CREATE OR REPLACE FUNCTION update_timestamp()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER memories_updated_at BEFORE UPDATE ON memories
    FOR EACH ROW EXECUTE FUNCTION update_timestamp();

-- View for active memories
CREATE VIEW v_active_memories AS
SELECT * FROM memories
WHERE status = 'ACTIVE'
AND (expires_at IS NULL OR expires_at > CURRENT_TIMESTAMP);

-- View for contested memories
CREATE VIEW v_contested_memories AS
SELECT m.* FROM memories m
WHERE m.status = 'CONTESTED'
OR EXISTS (
    SELECT 1 FROM memory_conflicts mc
    WHERE m.id = ANY(mc.memory_ids) AND mc.resolved_at IS NULL
);

-- View for memory statistics
CREATE VIEW v_memory_statistics AS
SELECT
    agent_id,
    COUNT(*) as total_memories,
    COUNT(CASE WHEN status = 'ACTIVE' THEN 1 END) as active_count,
    COUNT(CASE WHEN status = 'CONTESTED' THEN 1 END) as contested_count,
    AVG(CAST(trust_score AS NUMERIC)) as avg_trust_score
FROM memories m
LEFT JOIN memory_trust_assessments mta ON m.id = mta.memory_id
GROUP BY agent_id;
