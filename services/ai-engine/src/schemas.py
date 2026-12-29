"""Pydantic schemas for request/response validation."""

from datetime import datetime
from typing import Any, Optional

from pydantic import BaseModel, Field


# Memory Schemas
class MemoryBase(BaseModel):
    """Base memory schema."""

    content: str = Field(..., min_length=1, description="Memory content")
    source: str = Field(..., description="Memory source/origin")
    metadata: dict[str, Any] = Field(default_factory=dict, description="Additional metadata")


class MemoryCreate(MemoryBase):
    """Schema for creating a new memory."""

    agent_id: str = Field(..., description="ID of the agent creating the memory")
    source_credibility: Optional[str] = None


class MemoryUpdate(BaseModel):
    """Schema for updating a memory."""

    content: Optional[str] = None
    metadata: Optional[dict[str, Any]] = None


class MemoryResponse(MemoryBase):
    """Schema for memory response."""

    id: str
    agent_id: str
    status: str
    source_credibility: str
    created_at: datetime
    updated_at: datetime
    expires_at: Optional[datetime] = None
    embedding: Optional[list[float]] = None

    class Config:
        from_attributes = True


# Contradiction Schemas
class ContradictionBase(BaseModel):
    """Base contradiction schema."""

    contradiction_type: str = Field(..., description="Type of contradiction")
    description: str = Field(..., description="Detailed description of contradiction")


class ContradictionCreate(ContradictionBase):
    """Schema for creating a contradiction record."""

    memory_id: str
    conflicting_memory_id: str
    confidence_score: float = Field(..., ge=0, le=1)


class ContradictionResponse(ContradictionBase):
    """Schema for contradiction response."""

    id: str
    memory_id: str
    conflicting_memory_id: str
    confidence_score: float
    resolution_status: str
    created_at: datetime
    detected_at: datetime
    analysis: dict[str, Any]

    class Config:
        from_attributes = True


# Repair Schemas
class RepairBase(BaseModel):
    """Base repair schema."""

    repair_type: str = Field(..., description="Type of repair")
    reasoning: str = Field(..., description="Reasoning for the repair")


class RepairCreate(RepairBase):
    """Schema for creating a repair."""

    memory_id: str
    original_content: str
    repaired_content: str
    confidence_score: float = Field(..., ge=0, le=1)
    evidence_ids: list[str] = Field(default_factory=list)


class RepairResponse(RepairBase):
    """Schema for repair response."""

    id: str
    memory_id: str
    original_content: str
    repaired_content: str
    confidence_score: float
    status: str
    created_at: datetime
    applied_at: Optional[datetime] = None
    evidence_ids: list[str]

    class Config:
        from_attributes = True


# Provenance Schemas
class ProvenanceBase(BaseModel):
    """Base provenance schema."""

    source_agent_id: str
    source_type: str = Field(..., description="Type of source")
    confidence: float = Field(..., ge=0, le=1)


class ProvenanceCreate(ProvenanceBase):
    """Schema for creating provenance record."""

    memory_id: str
    reasoning: Optional[str] = None
    metadata: dict[str, Any] = Field(default_factory=dict)


class ProvenanceResponse(ProvenanceBase):
    """Schema for provenance response."""

    id: str
    memory_id: str
    created_at: datetime
    reasoning: Optional[str]
    metadata: dict[str, Any]

    class Config:
        from_attributes = True


# Trust Score Schemas
class TrustScoreFactors(BaseModel):
    """Detailed trust score factors."""

    source_credibility: float
    consistency: float
    evidence_quality: float
    temporal_recency: float
    corroboration: float


class TrustScoreResponse(BaseModel):
    """Schema for trust score response."""

    id: str
    memory_id: Optional[str]
    agent_id: str
    overall_score: float
    source_credibility_score: float
    consistency_score: float
    evidence_quality_score: float
    temporal_recency_score: float
    corroboration_score: float
    computed_at: datetime
    factors: dict[str, Any]

    class Config:
        from_attributes = True


# API Request/Response Schemas
class ExtractRequest(BaseModel):
    """Request for memory extraction."""

    content: str = Field(..., min_length=1, description="Raw content to extract memories from")
    agent_id: str = Field(..., description="Agent ID")
    source: str = Field(..., description="Source of the content")
    metadata: dict[str, Any] = Field(default_factory=dict)


class ExtractResponse(BaseModel):
    """Response for memory extraction."""

    extracted_memories: list[MemoryResponse]
    metadata_extraction_confidence: float
    processing_time_ms: float


class AnalyzeRequest(BaseModel):
    """Request for memory analysis."""

    memory_ids: list[str] = Field(..., description="IDs of memories to analyze")
    agent_id: str = Field(..., description="Agent ID")
    include_contradictions: bool = True
    include_trust_scores: bool = True


class AnalyzeResponse(BaseModel):
    """Response for memory analysis."""

    memories: list[MemoryResponse]
    contradictions: list[ContradictionResponse]
    trust_scores: list[TrustScoreResponse]
    analysis_summary: dict[str, Any]
    processing_time_ms: float


class DetectContradictionsRequest(BaseModel):
    """Request for contradiction detection."""

    memory_id: str = Field(..., description="ID of memory to check for contradictions")
    comparison_pool_size: int = Field(default=50, ge=1, le=1000)


class DetectContradictionsResponse(BaseModel):
    """Response for contradiction detection."""

    source_memory: MemoryResponse
    contradictions_found: list[ContradictionResponse]
    total_comparison_count: int
    processing_time_ms: float


class RepairRequest(BaseModel):
    """Request for memory repair."""

    memory_id: str = Field(..., description="ID of memory to repair")
    repair_type: str = Field(..., description="Type of repair to perform")
    reasoning: Optional[str] = None
    manual_fix: Optional[str] = None


class RepairResponse(BaseModel):
    """Response for repair operation."""

    repair_id: str
    memory_id: str
    repair_type: str
    original_content: str
    proposed_repair: str
    confidence_score: float
    status: str
    reasoning: str


class HealthCheckResponse(BaseModel):
    """Health check response."""

    status: str
    timestamp: datetime
    service: str
    version: str
    dependencies: dict[str, str]


class ErrorResponse(BaseModel):
    """Error response schema."""

    error: str
    message: str
    correlation_id: str
    timestamp: datetime
    path: Optional[str] = None
    details: Optional[dict[str, Any]] = None
