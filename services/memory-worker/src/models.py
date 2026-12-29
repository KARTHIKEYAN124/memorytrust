"""Data models for worker events and job state."""

from dataclasses import dataclass, field
from datetime import datetime
from enum import Enum
from typing import Any, Optional
from uuid import uuid4

from pydantic import BaseModel, Field


class JobStatus(str, Enum):
    """Job processing status."""

    PENDING = "PENDING"
    PROCESSING = "PROCESSING"
    SUCCESS = "SUCCESS"
    FAILED = "FAILED"
    DEAD_LETTER = "DEAD_LETTER"


class MemoryCandidateReceivedEvent(BaseModel):
    """Event triggered when a memory candidate is received."""

    event_id: str = Field(default_factory=lambda: str(uuid4()))
    external_id: str
    workspace_id: int
    agent_id: str
    content: str
    summary: Optional[str] = None
    category: str = "GENERAL"
    tags: set[str] = Field(default_factory=set)
    metadata: dict[str, str] = Field(default_factory=dict)
    source_context: Optional[str] = None
    source_agent: Optional[str] = None
    source_timestamp: Optional[str] = None
    created_at: datetime = Field(default_factory=datetime.utcnow)

    class Config:
        arbitrary_types_allowed = True


class MemoryCreatedEvent(BaseModel):
    """Event triggered when a memory is created."""

    event_id: str = Field(default_factory=lambda: str(uuid4()))
    memory_id: int
    external_id: str
    workspace_id: int
    content: str
    embedding: Optional[list[float]] = None
    trust_score: float = 0.0
    status: str = "ACTIVE"
    created_at: datetime = Field(default_factory=datetime.utcnow)

    class Config:
        arbitrary_types_allowed = True


class MemoryConflictDetectedEvent(BaseModel):
    """Event triggered when a memory conflict is detected."""

    event_id: str = Field(default_factory=lambda: str(uuid4()))
    conflict_id: str
    memory_id: int
    conflicting_memory_id: int
    workspace_id: int
    conflict_type: str
    similarity_score: float
    details: dict[str, Any] = Field(default_factory=dict)
    created_at: datetime = Field(default_factory=datetime.utcnow)

    class Config:
        arbitrary_types_allowed = True


class MemoryRepairRequestedEvent(BaseModel):
    """Event triggered when a memory repair is requested."""

    event_id: str = Field(default_factory=lambda: str(uuid4()))
    repair_id: str
    memory_id: int
    workspace_id: int
    repair_type: str  # MERGE, SUPERSEDE, REVERT, UPDATE
    target_memory_id: Optional[int] = None
    reason: str
    metadata: dict[str, Any] = Field(default_factory=dict)
    created_at: datetime = Field(default_factory=datetime.utcnow)

    class Config:
        arbitrary_types_allowed = True


class MemoryDeletionRequestedEvent(BaseModel):
    """Event triggered when memory deletion is requested."""

    event_id: str = Field(default_factory=lambda: str(uuid4()))
    deletion_id: str
    memory_id: int
    workspace_id: int
    reason: str
    force_delete: bool = False
    metadata: dict[str, Any] = Field(default_factory=dict)
    created_at: datetime = Field(default_factory=datetime.utcnow)

    class Config:
        arbitrary_types_allowed = True


class JobRecord(BaseModel):
    """Durable job record using transactional outbox pattern."""

    job_id: str = Field(default_factory=lambda: str(uuid4()))
    event_id: str
    event_type: str
    workspace_id: int
    status: JobStatus = JobStatus.PENDING
    retry_count: int = 0
    max_retries: int = 3
    last_error: Optional[str] = None
    payload: dict[str, Any] = Field(default_factory=dict)
    outbox_id: Optional[str] = None  # ID of outgoing event in outbox
    idempotency_key: str = Field(default_factory=lambda: str(uuid4()))
    created_at: datetime = Field(default_factory=datetime.utcnow)
    updated_at: datetime = Field(default_factory=datetime.utcnow)
    completed_at: Optional[datetime] = None

    class Config:
        arbitrary_types_allowed = True


class OutboxEvent(BaseModel):
    """Outbox pattern event for guaranteed delivery."""

    outbox_id: str = Field(default_factory=lambda: str(uuid4()))
    aggregate_id: str
    aggregate_type: str
    event_type: str
    payload: dict[str, Any]
    published: bool = False
    created_at: datetime = Field(default_factory=datetime.utcnow)
    published_at: Optional[datetime] = None

    class Config:
        arbitrary_types_allowed = True


@dataclass
class ProcessingMetrics:
    """Metrics for a processed event."""

    job_id: str
    event_id: str
    event_type: str
    workspace_id: int
    success: bool
    duration_ms: float
    retry_count: int = 0
    error: Optional[str] = None
    output: dict[str, Any] = field(default_factory=dict)
    timestamp: datetime = field(default_factory=datetime.utcnow)
