"""Job state management with transactional outbox pattern."""

import asyncio
import json
from datetime import datetime, timedelta
from typing import Optional

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from src.database import db
from src.logger import get_logger, set_operation_id
from src.models import JobRecord, JobStatus, OutboxEvent
from src.schemas import JobRecordSchema, OperationIdempotencySchema, OutboxEventSchema

logger = get_logger(__name__)


class JobManager:
    """Manages job state and durable processing with transactional outbox pattern."""

    async def create_job(
        self,
        event_id: str,
        event_type: str,
        workspace_id: int,
        payload: dict,
        idempotency_key: str,
    ) -> str:
        """Create a new job record for processing.

        Args:
            event_id: ID of the event being processed.
            event_type: Type of event.
            workspace_id: Workspace ID for multi-tenancy.
            payload: Event payload.
            idempotency_key: Key for idempotent operations.

        Returns:
            str: Job ID.
        """
        job = JobRecord(
            event_id=event_id,
            event_type=event_type,
            workspace_id=workspace_id,
            payload=payload,
            idempotency_key=idempotency_key,
            status=JobStatus.PENDING,
        )

        async with db.get_session() as session:
            db_job = JobRecordSchema(
                job_id=job.job_id,
                event_id=job.event_id,
                event_type=job.event_type,
                workspace_id=job.workspace_id,
                status=job.status.value,
                payload=job.payload,
                idempotency_key=job.idempotency_key,
            )
            session.add(db_job)
            await session.commit()

            logger.info(
                "Job created",
                extra={
                    "job_id": job.job_id,
                    "event_id": event_id,
                    "event_type": event_type,
                },
            )

        return job.job_id

    async def mark_processing(self, job_id: str) -> None:
        """Mark a job as being processed.

        Args:
            job_id: Job ID.
        """
        async with db.get_session() as session:
            stmt = select(JobRecordSchema).where(JobRecordSchema.job_id == job_id)
            result = await session.execute(stmt)
            job = result.scalar_one_or_none()

            if job:
                job.status = JobStatus.PROCESSING.value
                job.updated_at = datetime.utcnow()
                await session.commit()

                logger.debug("Job marked as processing", extra={"job_id": job_id})

    async def mark_success(self, job_id: str) -> None:
        """Mark a job as successfully processed.

        Args:
            job_id: Job ID.
        """
        async with db.get_session() as session:
            stmt = select(JobRecordSchema).where(JobRecordSchema.job_id == job_id)
            result = await session.execute(stmt)
            job = result.scalar_one_or_none()

            if job:
                job.status = JobStatus.SUCCESS.value
                job.retry_count = 0
                job.last_error = None
                job.updated_at = datetime.utcnow()
                job.completed_at = datetime.utcnow()
                await session.commit()

                logger.info("Job completed successfully", extra={"job_id": job_id})

    async def mark_failed(self, job_id: str, error: str, should_retry: bool = True) -> None:
        """Mark a job as failed.

        Args:
            job_id: Job ID.
            error: Error message.
            should_retry: Whether the job should be retried.
        """
        async with db.get_session() as session:
            stmt = select(JobRecordSchema).where(JobRecordSchema.job_id == job_id)
            result = await session.execute(stmt)
            job = result.scalar_one_or_none()

            if job:
                job.retry_count += 1
                job.last_error = error
                job.updated_at = datetime.utcnow()

                if job.retry_count >= job.max_retries or not should_retry:
                    job.status = JobStatus.DEAD_LETTER.value
                    logger.error(
                        "Job moved to dead letter queue",
                        extra={
                            "job_id": job_id,
                            "retry_count": job.retry_count,
                            "error": error,
                        },
                    )
                else:
                    job.status = JobStatus.PENDING.value
                    logger.warning(
                        "Job will be retried",
                        extra={
                            "job_id": job_id,
                            "retry_count": job.retry_count,
                            "error": error,
                        },
                    )

                await session.commit()

    async def create_outbox_event(
        self,
        aggregate_id: str,
        aggregate_type: str,
        event_type: str,
        payload: dict,
        job_id: Optional[str] = None,
    ) -> str:
        """Create an outbox event for guaranteed delivery.

        Args:
            aggregate_id: ID of the aggregate (memory, conflict, etc.).
            aggregate_type: Type of aggregate.
            event_type: Type of event.
            payload: Event payload.
            job_id: Optional job ID to link to.

        Returns:
            str: Outbox event ID.
        """
        outbox_event = OutboxEvent(
            aggregate_id=aggregate_id,
            aggregate_type=aggregate_type,
            event_type=event_type,
            payload=payload,
        )

        async with db.get_session() as session:
            db_outbox = OutboxEventSchema(
                outbox_id=outbox_event.outbox_id,
                aggregate_id=outbox_event.aggregate_id,
                aggregate_type=outbox_event.aggregate_type,
                event_type=outbox_event.event_type,
                payload=outbox_event.payload,
            )
            session.add(db_outbox)

            # Update job with outbox ID if provided
            if job_id:
                stmt = select(JobRecordSchema).where(JobRecordSchema.job_id == job_id)
                result = await session.execute(stmt)
                job = result.scalar_one_or_none()
                if job:
                    job.outbox_id = outbox_event.outbox_id

            await session.commit()

            logger.debug(
                "Outbox event created",
                extra={
                    "outbox_id": outbox_event.outbox_id,
                    "aggregate_id": aggregate_id,
                    "event_type": event_type,
                },
            )

        return outbox_event.outbox_id

    async def get_pending_jobs(self, limit: int = 10) -> list[dict]:
        """Get pending jobs for processing.

        Args:
            limit: Maximum number of jobs to retrieve.

        Returns:
            list[dict]: List of pending job records.
        """
        async with db.get_session() as session:
            stmt = (
                select(JobRecordSchema)
                .where(JobRecordSchema.status == JobStatus.PENDING.value)
                .limit(limit)
            )
            result = await session.execute(stmt)
            jobs = result.scalars().all()

            return [
                {
                    "job_id": job.job_id,
                    "event_id": job.event_id,
                    "event_type": job.event_type,
                    "workspace_id": job.workspace_id,
                    "payload": job.payload,
                    "retry_count": job.retry_count,
                }
                for job in jobs
            ]

    async def get_unpublished_outbox_events(self, limit: int = 100) -> list[dict]:
        """Get unpublished outbox events.

        Args:
            limit: Maximum number of events to retrieve.

        Returns:
            list[dict]: List of unpublished outbox events.
        """
        async with db.get_session() as session:
            stmt = (
                select(OutboxEventSchema)
                .where(OutboxEventSchema.published == False)
                .limit(limit)
            )
            result = await session.execute(stmt)
            events = result.scalars().all()

            return [
                {
                    "outbox_id": event.outbox_id,
                    "aggregate_id": event.aggregate_id,
                    "aggregate_type": event.aggregate_type,
                    "event_type": event.event_type,
                    "payload": event.payload,
                }
                for event in events
            ]

    async def mark_outbox_published(self, outbox_id: str) -> None:
        """Mark an outbox event as published.

        Args:
            outbox_id: Outbox event ID.
        """
        async with db.get_session() as session:
            stmt = select(OutboxEventSchema).where(OutboxEventSchema.outbox_id == outbox_id)
            result = await session.execute(stmt)
            event = result.scalar_one_or_none()

            if event:
                event.published = True
                event.published_at = datetime.utcnow()
                await session.commit()

                logger.debug("Outbox event marked as published", extra={"outbox_id": outbox_id})

    async def check_idempotency(
        self, operation_id: str, workspace_id: int
    ) -> Optional[dict]:
        """Check if an operation has been executed before (idempotency).

        Args:
            operation_id: Operation ID.
            workspace_id: Workspace ID.

        Returns:
            dict or None: Previous result if operation was executed, None otherwise.
        """
        async with db.get_session() as session:
            stmt = select(OperationIdempotencySchema).where(
                OperationIdempotencySchema.operation_id == operation_id,
                OperationIdempotencySchema.workspace_id == workspace_id,
            )
            result = await session.execute(stmt)
            idempotency = result.scalar_one_or_none()

            if idempotency:
                logger.debug(
                    "Idempotent operation detected",
                    extra={"operation_id": operation_id},
                )
                return idempotency.result

            return None

    async def record_operation(
        self, operation_id: str, workspace_id: int, operation_type: str, result: dict
    ) -> None:
        """Record the result of an operation for idempotency.

        Args:
            operation_id: Operation ID.
            workspace_id: Workspace ID.
            operation_type: Type of operation.
            result: Operation result.
        """
        async with db.get_session() as session:
            idempotency = OperationIdempotencySchema(
                operation_id=operation_id,
                workspace_id=workspace_id,
                operation_type=operation_type,
                result=result,
            )
            session.add(idempotency)
            await session.commit()

            logger.debug(
                "Operation recorded for idempotency",
                extra={"operation_id": operation_id},
            )

    async def cleanup_old_jobs(self, days: int = 7) -> int:
        """Clean up completed jobs older than specified days.

        Args:
            days: Number of days to keep.

        Returns:
            int: Number of records deleted.
        """
        cutoff_date = datetime.utcnow() - timedelta(days=days)

        async with db.get_session() as session:
            stmt = select(JobRecordSchema).where(
                JobRecordSchema.status.in_(
                    [JobStatus.SUCCESS.value, JobStatus.DEAD_LETTER.value]
                ),
                JobRecordSchema.completed_at < cutoff_date,
            )
            result = await session.execute(stmt)
            jobs = result.scalars().all()

            for job in jobs:
                await session.delete(job)

            await session.commit()

            logger.info(
                "Cleaned up old jobs",
                extra={"count": len(jobs), "days": days},
            )

            return len(jobs)


# Global job manager instance
job_manager = JobManager()
