"""Database models using SQLAlchemy ORM."""

import enum
from datetime import datetime

from sqlalchemy import (
    JSON,
    CheckConstraint,
    Column,
    DateTime,
    Enum,
    Float,
    ForeignKey,
    Index,
    Integer,
    String,
    Text,
    UniqueConstraint,
)
from sqlalchemy.ext.declarative import declarative_base
from sqlalchemy.orm import relationship

Base = declarative_base()


class MemoryStatus(str, enum.Enum):
    """Memory lifecycle status."""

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


class SourceCredibility(str, enum.Enum):
    """Source credibility levels."""

    HIGHLY_TRUSTED = "HIGHLY_TRUSTED"
    TRUSTED = "TRUSTED"
    NEUTRAL = "NEUTRAL"
    UNTRUSTED = "UNTRUSTED"
    MALICIOUS = "MALICIOUS"


class Memory(Base):
    """Core memory entity."""

    __tablename__ = "memories"

    id = Column(String(36), primary_key=True, index=True)
    agent_id = Column(String(255), nullable=False, index=True)
    content = Column(Text, nullable=False)
    source = Column(String(255), nullable=False)
    source_credibility = Column(Enum(SourceCredibility), default=SourceCredibility.NEUTRAL)
    status = Column(Enum(MemoryStatus), default=MemoryStatus.CANDIDATE, index=True)
    created_at = Column(DateTime, default=datetime.utcnow, index=True)
    updated_at = Column(DateTime, default=datetime.utcnow, onupdate=datetime.utcnow)
    expires_at = Column(DateTime, nullable=True, index=True)
    metadata = Column(JSON, default=dict)
    embedding = Column(JSON, nullable=True)  # Store embedding vector as JSON

    # Relationships
    contradictions = relationship(
        "Contradiction",
        foreign_keys="Contradiction.memory_id",
        back_populates="memory",
        cascade="all, delete-orphan",
    )
    repairs = relationship("Repair", back_populates="memory", cascade="all, delete-orphan")
    provenance_records = relationship("Provenance", back_populates="memory", cascade="all, delete-orphan")

    __table_args__ = (
        Index("idx_agent_status", "agent_id", "status"),
        Index("idx_agent_created", "agent_id", "created_at"),
        CheckConstraint("created_at <= updated_at", name="ck_memory_times"),
    )


class Contradiction(Base):
    """Detected contradictions between memories."""

    __tablename__ = "contradictions"

    id = Column(String(36), primary_key=True, index=True)
    memory_id = Column(String(36), ForeignKey("memories.id"), nullable=False, index=True)
    conflicting_memory_id = Column(String(36), ForeignKey("memories.id"), nullable=False, index=True)
    contradiction_type = Column(String(50), nullable=False)  # factual, temporal, logical, etc.
    confidence_score = Column(Float, nullable=False)
    description = Column(Text, nullable=False)
    resolution_status = Column(String(50), default="UNRESOLVED")
    created_at = Column(DateTime, default=datetime.utcnow, index=True)
    detected_at = Column(DateTime, default=datetime.utcnow)
    analysis = Column(JSON, default=dict)

    # Relationships
    memory = relationship("Memory", foreign_keys=[memory_id], back_populates="contradictions")
    conflicting_memory = relationship("Memory", foreign_keys=[conflicting_memory_id])

    __table_args__ = (
        Index("idx_memory_conflicts", "memory_id", "conflicting_memory_id"),
        CheckConstraint("confidence_score >= 0 AND confidence_score <= 1", name="ck_contradiction_confidence"),
    )


class Repair(Base):
    """Memory repair operations."""

    __tablename__ = "repairs"

    id = Column(String(36), primary_key=True, index=True)
    memory_id = Column(String(36), ForeignKey("memories.id"), nullable=False, index=True)
    repair_type = Column(String(50), nullable=False)  # update, merge, deduplicate, resolve_contradiction
    original_content = Column(Text, nullable=False)
    repaired_content = Column(Text, nullable=False)
    confidence_score = Column(Float, nullable=False)
    status = Column(String(50), default="PROPOSED")  # PROPOSED, APPROVED, APPLIED, REJECTED
    reasoning = Column(Text, nullable=False)
    created_at = Column(DateTime, default=datetime.utcnow, index=True)
    applied_at = Column(DateTime, nullable=True)
    evidence_ids = Column(JSON, default=list)  # List of supporting evidence memory IDs

    # Relationships
    memory = relationship("Memory", back_populates="repairs")

    __table_args__ = (
        Index("idx_memory_repairs", "memory_id", "status"),
        CheckConstraint("confidence_score >= 0 AND confidence_score <= 1", name="ck_repair_confidence"),
    )


class Provenance(Base):
    """Provenance tracking for memories."""

    __tablename__ = "provenance"

    id = Column(String(36), primary_key=True, index=True)
    memory_id = Column(String(36), ForeignKey("memories.id"), nullable=False, index=True)
    source_agent_id = Column(String(255), nullable=False)
    source_type = Column(String(50), nullable=False)  # direct_input, inference, corroboration, etc.
    confidence = Column(Float, nullable=False)
    reasoning = Column(Text, nullable=True)
    created_at = Column(DateTime, default=datetime.utcnow, index=True)
    metadata = Column(JSON, default=dict)

    # Relationships
    memory = relationship("Memory", back_populates="provenance_records")

    __table_args__ = (
        Index("idx_memory_provenance", "memory_id"),
        Index("idx_source_agent", "source_agent_id"),
        CheckConstraint("confidence >= 0 AND confidence <= 1", name="ck_provenance_confidence"),
    )


class TrustScore(Base):
    """Computed trust scores for memories."""

    __tablename__ = "trust_scores"

    id = Column(String(36), primary_key=True, index=True)
    memory_id = Column(String(36), ForeignKey("memories.id"), nullable=True, unique=True, index=True)
    agent_id = Column(String(255), nullable=False, index=True)
    overall_score = Column(Float, nullable=False)
    source_credibility_score = Column(Float, nullable=False)
    consistency_score = Column(Float, nullable=False)
    evidence_quality_score = Column(Float, nullable=False)
    temporal_recency_score = Column(Float, nullable=False)
    corroboration_score = Column(Float, nullable=False)
    computed_at = Column(DateTime, default=datetime.utcnow, index=True)
    factors = Column(JSON, default=dict)

    __table_args__ = (
        Index("idx_agent_trust", "agent_id", "overall_score"),
        CheckConstraint("overall_score >= 0 AND overall_score <= 1", name="ck_trust_overall"),
        CheckConstraint("source_credibility_score >= 0 AND source_credibility_score <= 1", name="ck_trust_credibility"),
        CheckConstraint("consistency_score >= 0 AND consistency_score <= 1", name="ck_trust_consistency"),
        CheckConstraint("evidence_quality_score >= 0 AND evidence_quality_score <= 1", name="ck_trust_evidence"),
        CheckConstraint("temporal_recency_score >= 0 AND temporal_recency_score <= 1", name="ck_trust_recency"),
        CheckConstraint("corroboration_score >= 0 AND corroboration_score <= 1", name="ck_trust_corroboration"),
    )


class EmbeddingCache(Base):
    """Cache for computed embeddings."""

    __tablename__ = "embedding_cache"

    id = Column(String(36), primary_key=True, index=True)
    content_hash = Column(String(64), unique=True, index=True, nullable=False)
    embedding = Column(JSON, nullable=False)
    model_name = Column(String(255), nullable=False)
    created_at = Column(DateTime, default=datetime.utcnow)
    last_accessed_at = Column(DateTime, default=datetime.utcnow, onupdate=datetime.utcnow)
    access_count = Column(Integer, default=1)

    __table_args__ = (
        Index("idx_embedding_model_hash", "model_name", "content_hash"),
    )


class AnalysisResult(Base):
    """Results of NLP analysis on memories."""

    __tablename__ = "analysis_results"

    id = Column(String(36), primary_key=True, index=True)
    memory_id = Column(String(36), ForeignKey("memories.id"), nullable=False, index=True)
    analysis_type = Column(String(50), nullable=False)  # contradiction, semantic_similarity, etc.
    result = Column(JSON, nullable=False)
    confidence = Column(Float, nullable=False)
    performed_at = Column(DateTime, default=datetime.utcnow)
    model_name = Column(String(255), nullable=False)

    __table_args__ = (
        Index("idx_memory_analysis", "memory_id", "analysis_type"),
        CheckConstraint("confidence >= 0 AND confidence <= 1", name="ck_analysis_confidence"),
    )
