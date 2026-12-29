"""
Data models for the MemoryTrust SDK.
"""

from datetime import datetime
from enum import Enum
from typing import Any, Optional
from uuid import UUID

from pydantic import BaseModel, Field


class MemoryStatus(str, Enum):
    """Enumeration of memory statuses."""

    CANDIDATE = "CANDIDATE"
    VALIDATING = "VALIDATING"
    REJECTED = "REJECTED"
    ACTIVE = "ACTIVE"
    CONTESTED = "CONTESTED"
    SUPERSEDED = "SUPERSEDED"
    EXPIRED = "EXPIRED"
    REPAIR_PENDING = "REPAIR_PENDING"
    DELETION_PENDING = "DELETION_PENDING"
    DELETED = "DELETED"


class TrustLevel(str, Enum):
    """Enumeration of trust levels."""

    CRITICAL = "CRITICAL"
    HIGH = "HIGH"
    MEDIUM = "MEDIUM"
    LOW = "LOW"
    UNKNOWN = "UNKNOWN"


class ConflictType(str, Enum):
    """Enumeration of conflict types."""

    CONTRADICTION = "CONTRADICTION"
    SUPERSESSION = "SUPERSESSION"
    POISONING = "POISONING"
    TEMPORAL_VIOLATION = "TEMPORAL_VIOLATION"
    AUTHORIZATION_BREACH = "AUTHORIZATION_BREACH"
    UNDETERMINED = "UNDETERMINED"


class VerificationMethod(str, Enum):
    """Enumeration of verification methods."""

    CHECKSUM = "CHECKSUM"
    CRYPTOGRAPHIC = "CRYPTOGRAPHIC"
    WITNESS = "WITNESS"
    SOURCE_VALIDATION = "SOURCE_VALIDATION"
    TEMPORAL_CONSISTENCY = "TEMPORAL_CONSISTENCY"
    PATTERN_ANALYSIS = "PATTERN_ANALYSIS"


class Provenance(BaseModel):
    """Source information and provenance of a memory."""

    source_id: str = Field(..., description="Unique identifier of the source")
    source_type: str = Field(
        ..., description="Type of source (agent, user, sensor, etc.)"
    )
    source_url: Optional[str] = Field(None, description="URL or URI of the source")
    captured_at: datetime = Field(..., description="When the memory was captured")
    captured_by: str = Field(..., description="Entity that captured the memory")
    checksum: str = Field(..., description="Cryptographic hash of the original data")
    metadata: dict[str, Any] = Field(
        default_factory=dict, description="Additional source metadata"
    )


class Memory(BaseModel):
    """Represents a single memory entry."""

    id: UUID = Field(..., description="Unique identifier of the memory")
    agent_id: str = Field(..., description="Agent ID that owns this memory")
    content: str = Field(..., description="The actual memory content")
    tags: list[str] = Field(default_factory=list, description="Tags for categorization")
    provenance: Provenance = Field(..., description="Source information")
    status: MemoryStatus = Field(
        default=MemoryStatus.CANDIDATE, description="Current status of the memory"
    )
    trust_level: TrustLevel = Field(
        default=TrustLevel.UNKNOWN, description="Computed trust level"
    )
    created_at: datetime = Field(..., description="When the memory was created")
    updated_at: datetime = Field(..., description="When the memory was last updated")
    expires_at: Optional[datetime] = Field(None, description="When the memory expires")
    embeddings: Optional[list[float]] = Field(
        None, description="Vector embeddings of the content"
    )
    related_memory_ids: list[str] = Field(
        default_factory=list, description="IDs of related memories"
    )
    metadata: dict[str, Any] = Field(
        default_factory=dict, description="Additional metadata"
    )

    class Config:
        """Pydantic configuration."""

        json_schema_extra = {
            "example": {
                "id": "550e8400-e29b-41d4-a716-446655440000",
                "agent_id": "agent-001",
                "content": "The user prefers coffee over tea",
                "tags": ["preferences", "user-profile"],
                "provenance": {
                    "source_id": "conversation-123",
                    "source_type": "conversation",
                    "captured_at": "2024-01-15T10:30:00Z",
                    "captured_by": "agent-001",
                    "checksum": "abc123def456",
                },
                "status": "ACTIVE",
                "trust_level": "HIGH",
                "created_at": "2024-01-15T10:30:00Z",
                "updated_at": "2024-01-15T10:30:00Z",
            }
        }


class MemoryTrustAssessment(BaseModel):
    """Assessment of a memory's trustworthiness."""

    memory_id: UUID = Field(..., description="ID of the assessed memory")
    trust_score: float = Field(
        ..., description="Numerical trust score from 0.0 to 1.0"
    )
    trust_level: TrustLevel = Field(..., description="Categorical trust level")
    factors: dict[str, float] = Field(
        default_factory=dict,
        description="Individual factors contributing to trust score",
    )
    verification_results: list[dict[str, Any]] = Field(
        default_factory=list,
        description="Results from various verification methods",
    )
    assessed_at: datetime = Field(..., description="When the assessment was performed")
    assessment_valid_until: datetime = Field(
        ..., description="When this assessment expires"
    )
    assessment_notes: str = Field(
        default="", description="Textual notes from the assessment"
    )

    class Config:
        """Pydantic configuration."""

        json_schema_extra = {
            "example": {
                "memory_id": "550e8400-e29b-41d4-a716-446655440000",
                "trust_score": 0.85,
                "trust_level": "HIGH",
                "factors": {
                    "source_reliability": 0.9,
                    "consistency_check": 0.8,
                    "age_factor": 0.7,
                },
                "assessed_at": "2024-01-15T10:35:00Z",
                "assessment_valid_until": "2024-02-15T10:35:00Z",
            }
        }


class ConflictReport(BaseModel):
    """Report of a detected memory conflict."""

    id: UUID = Field(..., description="Unique identifier of the conflict report")
    agent_id: str = Field(..., description="Agent ID involved in the conflict")
    memory_ids: list[UUID] = Field(..., description="IDs of conflicting memories")
    conflict_type: ConflictType = Field(..., description="Type of conflict detected")
    description: str = Field(..., description="Description of the conflict")
    severity: str = Field(
        ..., description="Severity level (critical, high, medium, low)"
    )
    evidence: dict[str, Any] = Field(
        default_factory=dict, description="Evidence supporting the conflict detection"
    )
    suggested_resolution: Optional[str] = Field(
        None, description="Suggested approach to resolve the conflict"
    )
    reported_at: datetime = Field(..., description="When the conflict was reported")
    resolved_at: Optional[datetime] = Field(None, description="When the conflict was resolved")
    resolution_method: Optional[str] = Field(
        None, description="Method used to resolve the conflict"
    )
    metadata: dict[str, Any] = Field(
        default_factory=dict, description="Additional metadata"
    )


class RepairRequest(BaseModel):
    """Request to repair a conflicted or damaged memory."""

    id: UUID = Field(..., description="Unique identifier of the repair request")
    memory_id: UUID = Field(..., description="ID of the memory to repair")
    agent_id: str = Field(..., description="Agent ID requesting the repair")
    repair_type: str = Field(
        ..., description="Type of repair (verify, restore, supersede, etc.)"
    )
    description: str = Field(..., description="Description of what needs repair")
    proposed_content: Optional[str] = Field(
        None, description="Proposed corrected content"
    )
    evidence_references: list[str] = Field(
        default_factory=list,
        description="References to evidence supporting the repair",
    )
    priority: str = Field(default="MEDIUM", description="Priority level of the repair")
    requested_at: datetime = Field(..., description="When the repair was requested")
    completed_at: Optional[datetime] = Field(None, description="When the repair was completed")
    status: str = Field(default="PENDING", description="Current status of the repair")
    result: Optional[dict[str, Any]] = Field(None, description="Result of the repair operation")


class MemoryHistory(BaseModel):
    """Historical record of a memory's changes."""

    memory_id: UUID = Field(..., description="ID of the memory")
    version: int = Field(..., description="Version number of this entry")
    content: str = Field(..., description="Content at this version")
    status: MemoryStatus = Field(..., description="Status at this version")
    changed_by: str = Field(..., description="Entity that made the change")
    change_reason: str = Field(..., description="Reason for the change")
    changed_at: datetime = Field(..., description="When the change was made")
    previous_version: Optional[int] = Field(None, description="Previous version number")
    metadata: dict[str, Any] = Field(
        default_factory=dict, description="Additional metadata about the change"
    )


class VerificationResult(BaseModel):
    """Result of a memory verification operation."""

    memory_id: UUID = Field(..., description="ID of the verified memory")
    verification_method: VerificationMethod = Field(
        ..., description="Method used for verification"
    )
    is_valid: bool = Field(..., description="Whether the memory passed verification")
    confidence: float = Field(
        ..., description="Confidence level of the verification result"
    )
    details: dict[str, Any] = Field(
        default_factory=dict, description="Detailed verification information"
    )
    verified_at: datetime = Field(..., description="When the verification was performed")


class SearchQuery(BaseModel):
    """Query for searching memories."""

    query: str = Field(..., description="Search query text")
    tags: list[str] = Field(default_factory=list, description="Filter by tags")
    status: Optional[MemoryStatus] = Field(None, description="Filter by status")
    trust_level_min: Optional[TrustLevel] = Field(
        None, description="Minimum trust level filter"
    )
    created_after: Optional[datetime] = Field(
        None, description="Filter memories created after this date"
    )
    created_before: Optional[datetime] = Field(
        None, description="Filter memories created before this date"
    )
    limit: int = Field(default=10, description="Maximum number of results")
    offset: int = Field(default=0, description="Result offset for pagination")


class SearchResponse(BaseModel):
    """Response from a memory search query."""

    memories: list[Memory] = Field(..., description="Matching memories")
    total_count: int = Field(..., description="Total number of matching memories")
    limit: int = Field(..., description="Query limit")
    offset: int = Field(..., description="Query offset")
    relevance_scores: dict[str, float] = Field(
        default_factory=dict, description="Relevance score for each memory"
    )
