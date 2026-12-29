"""SQLAlchemy ORM schemas for job and outbox tables."""

from datetime import datetime
from typing import Optional

from sqlalchemy import Boolean, Column, DateTime, Integer, String, Text, func
from sqlalchemy.dialects.postgresql import JSON

from src.database import Base
from src.models import JobStatus


class JobRecordSchema(Base):
    """ORM schema for job records (transactional outbox)."""

    __tablename__ = "worker_jobs"

    id = Column(Integer, primary_key=True, autoincrement=True)
    job_id = Column(String(100), unique=True, nullable=False, index=True)
    event_id = Column(String(100), nullable=False, index=True)
    event_type = Column(String(100), nullable=False)
    workspace_id = Column(Integer, nullable=False, index=True)
    status = Column(String(50), nullable=False, default=JobStatus.PENDING.value)
    retry_count = Column(Integer, default=0)
    max_retries = Column(Integer, default=3)
    last_error = Column(Text, nullable=True)
    payload = Column(JSON, nullable=False)
    outbox_id = Column(String(100), nullable=True)
    idempotency_key = Column(String(100), unique=True, nullable=False, index=True)
    created_at = Column(DateTime, nullable=False, server_default=func.now())
    updated_at = Column(DateTime, nullable=False, server_default=func.now(), onupdate=func.now())
    completed_at = Column(DateTime, nullable=True)

    def __repr__(self) -> str:
        return f"<JobRecord job_id={self.job_id} status={self.status}>"


class OutboxEventSchema(Base):
    """ORM schema for outbox events (guaranteed delivery)."""

    __tablename__ = "worker_outbox"

    id = Column(Integer, primary_key=True, autoincrement=True)
    outbox_id = Column(String(100), unique=True, nullable=False, index=True)
    aggregate_id = Column(String(100), nullable=False, index=True)
    aggregate_type = Column(String(100), nullable=False)
    event_type = Column(String(100), nullable=False)
    payload = Column(JSON, nullable=False)
    published = Column(Boolean, default=False, index=True)
    created_at = Column(DateTime, nullable=False, server_default=func.now())
    published_at = Column(DateTime, nullable=True)

    def __repr__(self) -> str:
        return f"<OutboxEvent aggregate_id={self.aggregate_id} event_type={self.event_type}>"


class OperationIdempotencySchema(Base):
    """ORM schema for tracking idempotent operations."""

    __tablename__ = "worker_idempotency"

    id = Column(Integer, primary_key=True, autoincrement=True)
    operation_id = Column(String(100), unique=True, nullable=False, index=True)
    workspace_id = Column(Integer, nullable=False, index=True)
    operation_type = Column(String(100), nullable=False)
    result = Column(JSON, nullable=False)
    created_at = Column(DateTime, nullable=False, server_default=func.now())

    def __repr__(self) -> str:
        return f"<OperationIdempotency operation_id={self.operation_id}>"
