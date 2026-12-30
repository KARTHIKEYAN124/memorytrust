"""Pydantic models matching the Spring API and the local demo."""
from datetime import datetime
from enum import Enum
from typing import Any, Optional
from pydantic import BaseModel, ConfigDict, Field


def _camel(name: str) -> str:
    first, *rest = name.split("_")
    return first + "".join(part.capitalize() for part in rest)


class APIModel(BaseModel):
    model_config = ConfigDict(alias_generator=_camel, populate_by_name=True, extra="ignore", coerce_numbers_to_str=True)


class MemoryStatus(str, Enum):
    CANDIDATE="CANDIDATE"; VALIDATING="VALIDATING"; REJECTED="REJECTED"; ACTIVE="ACTIVE"
    CONTESTED="CONTESTED"; SUPERSEDED="SUPERSEDED"; EXPIRED="EXPIRED"; REPAIR_PENDING="REPAIR_PENDING"
    DELETION_PENDING="DELETION_PENDING"; DELETED="DELETED"


class TrustLevel(str, Enum):
    CRITICAL="CRITICAL"; HIGH="HIGH"; MEDIUM="MEDIUM"; LOW="LOW"; UNKNOWN="UNKNOWN"


class ConflictType(str, Enum):
    CONTRADICTION="CONTRADICTION"; SUPERSESSION="SUPERSESSION"; POISONING="POISONING"
    TEMPORAL_VIOLATION="TEMPORAL_VIOLATION"; AUTHORIZATION_BREACH="AUTHORIZATION_BREACH"; UNDETERMINED="UNDETERMINED"


class VerificationMethod(str, Enum):
    CHECKSUM="CHECKSUM"; CRYPTOGRAPHIC="CRYPTOGRAPHIC"; WITNESS="WITNESS"; SOURCE_VALIDATION="SOURCE_VALIDATION"
    TEMPORAL_CONSISTENCY="TEMPORAL_CONSISTENCY"; PATTERN_ANALYSIS="PATTERN_ANALYSIS"


class Provenance(APIModel):
    source_id: str = ""
    source_type: str = ""
    source_url: Optional[str] = None
    captured_at: Optional[datetime] = None
    captured_by: str = ""
    checksum: str = ""
    metadata: dict[str, Any] = Field(default_factory=dict)


class Memory(APIModel):
    id: str
    external_id: Optional[str] = None
    workspace_id: Optional[int] = None
    agent_id: str = ""
    content: str
    summary: Optional[str] = None
    category: Optional[str] = None
    tags: list[str] = Field(default_factory=list)
    provenance: Optional[Provenance] = None
    status: str = MemoryStatus.CANDIDATE.value
    trust_level: Optional[str] = None
    trust_score: Optional[float] = None
    source_context: Optional[str] = None
    created_at: datetime
    updated_at: datetime
    expires_at: Optional[datetime] = None
    related_memory_ids: list[str] = Field(default_factory=list)
    metadata: dict[str, Any] = Field(default_factory=dict)


class Page(APIModel):
    items: list[Any]
    total: int
    page: int
    size: int
    total_pages: int = 0


class SearchQuery(APIModel):
    query: str
    tags: list[str] = Field(default_factory=list)
    status: Optional[MemoryStatus] = None
    trust_level_min: Optional[TrustLevel] = None
    created_after: Optional[datetime] = None
    created_before: Optional[datetime] = None
    limit: int = 10
    offset: int = 0


class SearchResponse(APIModel):
    memories: list[Memory]
    total_count: int
    limit: int
    offset: int
    relevance_scores: dict[str, float] = Field(default_factory=dict)


class ConflictReport(APIModel):
    id: str
    agent_id: str = ""
    memory_ids: list[str] = Field(default_factory=list)
    conflict_type: str
    description: str = ""
    severity: str = "MEDIUM"
    status: Optional[str] = None
    similarity_score: Optional[float] = None
    evidence: dict[str, Any] = Field(default_factory=dict)
    suggested_resolution: Optional[str] = None
    reported_at: Optional[datetime] = None
    resolved_at: Optional[datetime] = None
    resolution_method: Optional[str] = None
    metadata: dict[str, Any] = Field(default_factory=dict)


class ConflictResolution(APIModel):
    conflict_id: str
    status: str
    strategy: str
    retained_memory_id: Optional[str] = None
    superseded_memory_id: Optional[str] = None
    resolved_at: Optional[datetime] = None
    description: Optional[str] = None


class RepairRequest(APIModel):
    id: str
    job_id: Optional[str] = None
    memory_id: str
    workspace_id: Optional[int] = None
    agent_id: str = ""
    repair_type: str = ""
    description: str = ""
    proposed_content: Optional[str] = None
    evidence_references: list[str] = Field(default_factory=list)
    priority: str = "MEDIUM"
    requested_at: Optional[datetime] = None
    completed_at: Optional[datetime] = None
    status: str = "PENDING"
    strategy: Optional[str] = None
    result: Optional[dict[str, Any]] = None


class MemoryHistory(APIModel):
    memory_id: str
    version: int = 0
    content: str = ""
    status: str = ""
    changed_by: str = ""
    change_reason: str = ""
    changed_at: datetime
    previous_version: Optional[int] = None
    metadata: dict[str, Any] = Field(default_factory=dict)


class VerificationResult(APIModel):
    memory_id: str
    verification_method: str = "SOURCE_VALIDATION"
    is_valid: bool
    confidence: float = 0
    details: dict[str, Any] = Field(default_factory=dict)
    verified_at: datetime


class MemoryTrustAssessment(APIModel):
    memory_id: str
    trust_score: float
    trust_level: str
    factors: dict[str, float] = Field(default_factory=dict)
    verification_results: list[dict[str, Any]] = Field(default_factory=list)
    assessed_at: datetime
    assessment_valid_until: Optional[datetime] = None
    assessment_notes: str = ""


class AuthResponse(APIModel):
    user_id: Optional[str] = None
    username: Optional[str] = None
    email: Optional[str] = None
    access_token: Optional[str] = None
    refresh_token: Optional[str] = None
    token_type: Optional[str] = None
    expires_in: Optional[int] = None
    role: Optional[str] = None
    user: Optional[dict[str, Any]] = None
