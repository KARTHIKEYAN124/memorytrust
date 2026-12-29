"""
Event definitions for MemoryTrust Kafka events.

This module provides Python dataclasses for all MemoryTrust events,
enabling type-safe event handling and serialization.
"""

from dataclasses import dataclass, field
from datetime import datetime
from enum import Enum
from typing import Any, Optional
from uuid import UUID


class EventType(str, Enum):
    """Enumeration of all MemoryTrust event types."""

    MEMORY_CANDIDATE_RECEIVED = "MemoryCandidateReceived"
    MEMORY_CREATED = "MemoryCreated"
    MEMORY_VERIFIED = "MemoryVerified"
    MEMORY_CONFLICT_DETECTED = "MemoryConflictDetected"
    MEMORY_QUARANTINED = "MemoryQuarantined"
    MEMORY_TRUST_UPDATED = "MemoryTrustUpdated"
    MEMORY_EXPIRED = "MemoryExpired"
    MEMORY_REPAIR_REQUESTED = "MemoryRepairRequested"
    MEMORY_REPAIR_COMPLETED = "MemoryRepairCompleted"
    MEMORY_DELETION_REQUESTED = "MemoryDeletionRequested"
    MEMORY_DELETION_COMPLETED = "MemoryDeletionCompleted"
    SECURITY_INCIDENT_DETECTED = "SecurityIncidentDetected"


class ConflictType(str, Enum):
    """Types of memory conflicts."""

    CONTRADICTION = "CONTRADICTION"
    SUPERSESSION = "SUPERSESSION"
    POISONING = "POISONING"
    TEMPORAL_VIOLATION = "TEMPORAL_VIOLATION"
    AUTHORIZATION_BREACH = "AUTHORIZATION_BREACH"
    UNDETERMINED = "UNDETERMINED"


class QuarantineReason(str, Enum):
    """Reasons for quarantining a memory."""

    SUSPECTED_POISONING = "SUSPECTED_POISONING"
    AUTHORIZATION_FAILURE = "AUTHORIZATION_FAILURE"
    INTEGRITY_VIOLATION = "INTEGRITY_VIOLATION"
    ANOMALY_DETECTED = "ANOMALY_DETECTED"


class RepairType(str, Enum):
    """Types of memory repairs."""

    VERIFY = "VERIFY"
    RESTORE = "RESTORE"
    SUPERSEDE = "SUPERSEDE"
    UPDATE = "UPDATE"


class IncidentType(str, Enum):
    """Types of security incidents."""

    UNAUTHORIZED_ACCESS = "UNAUTHORIZED_ACCESS"
    POISONING_ATTEMPT = "POISONING_ATTEMPT"
    DATA_BREACH = "DATA_BREACH"
    ANOMALY = "ANOMALY"


class Severity(str, Enum):
    """Severity levels."""

    CRITICAL = "CRITICAL"
    HIGH = "HIGH"
    MEDIUM = "MEDIUM"
    LOW = "LOW"


class Priority(str, Enum):
    """Priority levels."""

    LOW = "LOW"
    MEDIUM = "MEDIUM"
    HIGH = "HIGH"
    CRITICAL = "CRITICAL"


class TrustLevel(str, Enum):
    """Trust levels for memories."""

    CRITICAL = "CRITICAL"
    HIGH = "HIGH"
    MEDIUM = "MEDIUM"
    LOW = "LOW"
    UNKNOWN = "UNKNOWN"


@dataclass
class Source:
    """Source information for a memory."""

    id: str
    type: str
    url: Optional[str] = None
    metadata: dict[str, Any] = field(default_factory=dict)


@dataclass
class MemoryCandidateReceived:
    """Event: A new memory candidate has been received."""

    event_id: UUID
    timestamp: datetime
    memory_id: UUID
    agent_id: str
    content: str
    source: Source
    metadata: dict[str, Any] = field(default_factory=dict)

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_CANDIDATE_RECEIVED.value,
            "timestamp": self.timestamp.isoformat(),
            "memoryId": str(self.memory_id),
            "agentId": self.agent_id,
            "content": self.content,
            "source": {
                "id": self.source.id,
                "type": self.source.type,
                "url": self.source.url,
                "metadata": self.source.metadata,
            },
            "metadata": self.metadata,
        }


@dataclass
class MemoryCreated:
    """Event: A memory has been created."""

    event_id: UUID
    timestamp: datetime
    memory_id: UUID
    agent_id: str
    content: str
    trust_level: TrustLevel
    tags: list[str] = field(default_factory=list)

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_CREATED.value,
            "timestamp": self.timestamp.isoformat(),
            "memoryId": str(self.memory_id),
            "agentId": self.agent_id,
            "content": self.content,
            "trustLevel": self.trust_level.value,
            "tags": self.tags,
        }


@dataclass
class MemoryVerified:
    """Event: A memory has been verified."""

    event_id: UUID
    timestamp: datetime
    memory_id: UUID
    trust_score: float
    verification_method: str
    is_valid: bool

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_VERIFIED.value,
            "timestamp": self.timestamp.isoformat(),
            "memoryId": str(self.memory_id),
            "trustScore": self.trust_score,
            "verificationMethod": self.verification_method,
            "isValid": self.is_valid,
        }


@dataclass
class MemoryConflictDetected:
    """Event: A memory conflict has been detected."""

    event_id: UUID
    timestamp: datetime
    conflict_id: UUID
    agent_id: str
    memory_ids: list[UUID]
    conflict_type: ConflictType
    severity: Severity
    description: str

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_CONFLICT_DETECTED.value,
            "timestamp": self.timestamp.isoformat(),
            "conflictId": str(self.conflict_id),
            "agentId": self.agent_id,
            "memoryIds": [str(mid) for mid in self.memory_ids],
            "conflictType": self.conflict_type.value,
            "severity": self.severity.value,
            "description": self.description,
        }


@dataclass
class MemoryQuarantined:
    """Event: A memory has been quarantined."""

    event_id: UUID
    timestamp: datetime
    memory_id: UUID
    quarantine_reason: QuarantineReason
    reason: Optional[str] = None

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_QUARANTINED.value,
            "timestamp": self.timestamp.isoformat(),
            "memoryId": str(self.memory_id),
            "quarantineReason": self.quarantine_reason.value,
            "reason": self.reason,
        }


@dataclass
class MemoryTrustUpdated:
    """Event: A memory's trust level has been updated."""

    event_id: UUID
    timestamp: datetime
    memory_id: UUID
    previous_trust_level: TrustLevel
    new_trust_level: TrustLevel
    trust_score: float
    factors: dict[str, float] = field(default_factory=dict)

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_TRUST_UPDATED.value,
            "timestamp": self.timestamp.isoformat(),
            "memoryId": str(self.memory_id),
            "previousTrustLevel": self.previous_trust_level.value,
            "newTrustLevel": self.new_trust_level.value,
            "trustScore": self.trust_score,
            "factors": self.factors,
        }


@dataclass
class MemoryExpired:
    """Event: A memory has expired."""

    event_id: UUID
    timestamp: datetime
    memory_id: UUID
    expiration_reason: Optional[str] = None

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_EXPIRED.value,
            "timestamp": self.timestamp.isoformat(),
            "memoryId": str(self.memory_id),
            "expirationReason": self.expiration_reason,
        }


@dataclass
class MemoryRepairRequested:
    """Event: A memory repair has been requested."""

    event_id: UUID
    timestamp: datetime
    repair_request_id: UUID
    memory_id: UUID
    agent_id: str
    repair_type: str
    priority: Priority

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_REPAIR_REQUESTED.value,
            "timestamp": self.timestamp.isoformat(),
            "repairRequestId": str(self.repair_request_id),
            "memoryId": str(self.memory_id),
            "agentId": self.agent_id,
            "repairType": self.repair_type,
            "priority": self.priority.value,
        }


@dataclass
class MemoryRepairCompleted:
    """Event: A memory repair has been completed."""

    event_id: UUID
    timestamp: datetime
    repair_request_id: UUID
    memory_id: UUID
    success: bool
    result: dict[str, Any] = field(default_factory=dict)

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_REPAIR_COMPLETED.value,
            "timestamp": self.timestamp.isoformat(),
            "repairRequestId": str(self.repair_request_id),
            "memoryId": str(self.memory_id),
            "success": self.success,
            "result": self.result,
        }


@dataclass
class MemoryDeletionRequested:
    """Event: A memory deletion has been requested."""

    event_id: UUID
    timestamp: datetime
    memory_id: UUID
    reason: str
    requested_by: Optional[str] = None

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_DELETION_REQUESTED.value,
            "timestamp": self.timestamp.isoformat(),
            "memoryId": str(self.memory_id),
            "reason": self.reason,
            "requestedBy": self.requested_by,
        }


@dataclass
class MemoryDeletionCompleted:
    """Event: A memory deletion has been completed."""

    event_id: UUID
    timestamp: datetime
    memory_id: UUID
    deleted_from: list[str] = field(default_factory=list)

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.MEMORY_DELETION_COMPLETED.value,
            "timestamp": self.timestamp.isoformat(),
            "memoryId": str(self.memory_id),
            "deletedFrom": self.deleted_from,
        }


@dataclass
class SecurityIncidentDetected:
    """Event: A security incident has been detected."""

    event_id: UUID
    timestamp: datetime
    incident_id: UUID
    incident_type: IncidentType
    severity: Severity
    description: str
    affected_memories: list[UUID] = field(default_factory=list)

    def to_dict(self) -> dict[str, Any]:
        """Convert to dictionary."""
        return {
            "eventId": str(self.event_id),
            "eventType": EventType.SECURITY_INCIDENT_DETECTED.value,
            "timestamp": self.timestamp.isoformat(),
            "incidentId": str(self.incident_id),
            "incidentType": self.incident_type.value,
            "severity": self.severity.value,
            "affectedMemories": [str(mid) for mid in self.affected_memories],
            "description": self.description,
        }
