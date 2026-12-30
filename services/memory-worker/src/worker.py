"""Main worker implementation with Kafka consumer and job processing."""

import asyncio
import json
import logging
from datetime import datetime, timedelta
from typing import Any, Callable, Optional

from fastapi import FastAPI
from kafka import KafkaConsumer
from kafka.errors import KafkaError
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from uvicorn import Server, Config

from src.config import Settings
from src.database import Base, db
from src.event_handlers import EventHandlers
from src.job_manager import job_manager
from src.kafka_client import kafka_client
from src.logger import get_logger, set_correlation_id, set_operation_id
from src.models import JobStatus
from src.schemas import JobRecordSchema, OutboxEventSchema
from src.services.cache_service import cache_service
from src.services.embedding_service import embedding_service
from src.services.graph_service import graph_service

logger = get_logger(__name__)


class MemoryWorker:
    """Main memory worker orchestrating event processing."""

    def __init__(self, settings: Settings):
        """Initialize the worker.

        Args:
            settings: Application settings.
        """
        self.settings = settings
        self.event_handlers = EventHandlers()
        self.health_app: Optional[FastAPI] = None
        self.consumers: dict[str, KafkaConsumer] = {}
        self.health_server: Optional[Server] = None
        self._running = False
        self._tasks: list[asyncio.Task] = []

    async def initialize(self) -> None:
        """Initialize worker components."""
        logger.info("Initializing memory worker components...")

        try:
            # Initialize database
            await db.initialize()

            # Create tables
            async with db._async_engine.begin() as conn:
                await conn.run_sync(Base.metadata.create_all)
            logger.info("Database tables created")

            # Initialize services
            await embedding_service.initialize()
            await cache_service.initialize()
            await graph_service.initialize()

            # Initialize Kafka
            if self.settings.enable_kafka:
                kafka_client.initialize()

            self._running = True
            logger.info("Worker initialization complete")

        except Exception as e:
            logger.exception("Worker initialization failed", extra={"error": str(e)})
            raise

    async def cleanup(self) -> None:
        """Clean up worker resources."""
        logger.info("Cleaning up worker resources...")

        try:
            self._running = False

            # Cancel all tasks
            for task in self._tasks:
                if not task.done():
                    task.cancel()

            # Clean up services
            await embedding_service.cleanup()
            await cache_service.cleanup()
            await graph_service.cleanup()

            # Close Kafka
            kafka_client.close()

            # Close consumers
            for consumer in self.consumers.values():
                consumer.close()

            # Close database
            await db.close()

            logger.info("Worker cleanup complete")

        except Exception as e:
            logger.exception("Error during cleanup", extra={"error": str(e)})

    async def start_health_check_server(self) -> None:
        """Start health check HTTP server."""
        try:
            app = FastAPI(title=self.settings.app_name)
            self.health_app = app

            @app.get("/health")
            async def health_check() -> dict[str, Any]:
                """Health check endpoint."""
                return {
                    "status": "healthy" if self._running else "stopped",
                    "version": self.settings.app_version,
                    "timestamp": datetime.utcnow().isoformat(),
                }

            @app.get("/health/ready")
            async def readiness_check() -> dict[str, Any]:
                """Readiness check endpoint."""
                return {
                    "ready": self._running,
                    "workers": len(self.consumers),
                }

            config = Config(app=app, host="0.0.0.0", port=self.settings.health_check_port)
            self.health_server = Server(config)
            await self.health_server.serve()

        except asyncio.CancelledError:
            logger.info("Health check server shutdown")
        except Exception as e:
            logger.exception("Health check server error", extra={"error": str(e)})

    async def consume_events(self, topic: str, handler_name: str) -> None:
        """Consume events from a Kafka topic.

        Args:
            topic: Kafka topic to consume from.
            handler_name: Name of the event handler method.
        """
        consumer = kafka_client.create_consumer(topic)
        self.consumers[topic] = consumer

        logger.info(
            "Starting event consumer",
            extra={"topic": topic, "handler": handler_name},
        )

        try:
            while self._running:
                try:
                    # Poll for messages
                    messages = consumer.poll(
                        timeout_ms=self.settings.kafka.consumer_timeout_ms,
                        max_records=self.settings.kafka.max_poll_records,
                    )

                    for topic_partition, records in messages.items():
                        for message in records:
                            await self._process_message(
                                message.value, handler_name, message.offset
                            )

                    # Commit offsets
                    consumer.commit()

                except asyncio.CancelledError:
                    logger.info("Consumer cancelled")
                    break

                except Exception as e:
                    logger.exception(
                        "Error in message polling",
                        extra={"topic": topic, "error": str(e)},
                    )
                    await asyncio.sleep(1)

        finally:
            consumer.close()
            del self.consumers[topic]
            logger.info("Event consumer stopped", extra={"topic": topic})

    async def _process_message(
        self, event_data: dict, handler_name: str, offset: int
    ) -> None:
        """Process a single Kafka message.

        Args:
            event_data: Event payload.
            handler_name: Name of handler method.
            offset: Message offset.
        """
        event_id = event_data.get("event_id", "unknown")
        set_correlation_id(event_id)

        logger.debug(
            "Processing message",
            extra={"event_id": event_id, "handler": handler_name, "offset": offset},
        )

        try:
            job_id = None
            # Create job record
            job_id = await job_manager.create_job(
                event_id=event_id,
                event_type=handler_name,
                workspace_id=event_data.get("workspace_id", 0),
                payload=event_data,
                idempotency_key=event_data.get("event_id", event_id),
            )

            set_operation_id(job_id)

            # Mark as processing
            await job_manager.mark_processing(job_id)

            # Get handler
            handler = getattr(self.event_handlers, handler_name)
            if not handler:
                raise ValueError(f"Unknown handler: {handler_name}")

            # Execute handler with timeout
            result = await asyncio.wait_for(
                handler(event_data),
                timeout=self.settings.jobs.timeout_seconds,
            )

            # Mark as success
            await job_manager.mark_success(job_id)
            logger.info("Message processed successfully", extra={"job_id": job_id})

        except asyncio.TimeoutError:
            error_msg = f"Processing timeout after {self.settings.jobs.timeout_seconds}s"
            if job_id:
                await job_manager.mark_failed(job_id, error_msg, should_retry=True)
            kafka_client.send_to_dead_letter_queue(event_data, error_msg)

        except Exception as e:
            error_msg = str(e)
            # Determine if should retry (based on error type, could be extended)
            should_retry = not isinstance(e, ValueError)
            if job_id:
                await job_manager.mark_failed(job_id, error_msg, should_retry=should_retry)

            if not should_retry:
                kafka_client.send_to_dead_letter_queue(event_data, error_msg)

            logger.exception(
                "Error processing message",
                extra={"job_id": job_id, "error": error_msg},
            )

    async def start_outbox_publisher(self, interval_seconds: int = 5) -> None:
        """Start background task to publish outbox events.

        Args:
            interval_seconds: Interval between publishing cycles.
        """
        logger.info("Starting outbox publisher")

        try:
            while self._running:
                try:
                    # Get unpublished events
                    events = await job_manager.get_unpublished_outbox_events(limit=100)

                    for event in events:
                        try:
                            # Publish to Kafka
                            topic = f"memory.{event['event_type'].lower()}"
                            kafka_client.send_message(
                                topic, event["payload"], key=event["aggregate_id"]
                            )

                            # Mark as published
                            await job_manager.mark_outbox_published(event["outbox_id"])

                            logger.debug(
                                "Outbox event published",
                                extra={"outbox_id": event["outbox_id"]},
                            )

                        except Exception as e:
                            logger.warning(
                                "Failed to publish outbox event",
                                extra={"outbox_id": event["outbox_id"], "error": str(e)},
                            )

                    # Sleep before next cycle
                    await asyncio.sleep(interval_seconds)

                except asyncio.CancelledError:
                    break

        except Exception as e:
            logger.exception("Outbox publisher error", extra={"error": str(e)})

    async def start_job_retry_manager(self, interval_seconds: int = 10) -> None:
        """Start background task to retry failed jobs.

        Args:
            interval_seconds: Interval between retry cycles.
        """
        logger.info("Starting job retry manager")

        try:
            while self._running:
                try:
                    # Get pending jobs
                    jobs = await job_manager.get_pending_jobs(limit=50)

                    for job in jobs:
                        logger.debug(
                            "Retrying job",
                            extra={"job_id": job["job_id"], "retry_count": job["retry_count"]},
                        )

                        # Publish event back to Kafka for reprocessing
                        handler_name = job["event_type"]
                        topic = self.settings.kafka.topics.get(
                            handler_name.lower(), f"memory.{handler_name.lower()}"
                        )
                        kafka_client.send_message(topic, job["payload"])

                    # Sleep before next cycle
                    await asyncio.sleep(interval_seconds)

                except asyncio.CancelledError:
                    break

        except Exception as e:
            logger.exception("Job retry manager error", extra={"error": str(e)})

    async def start_cleanup_manager(self, interval_seconds: int = 3600) -> None:
        """Start background task for periodic cleanup.

        Args:
            interval_seconds: Interval between cleanup cycles.
        """
        logger.info("Starting cleanup manager")

        try:
            while self._running:
                try:
                    # Clean up old jobs
                    deleted_count = await job_manager.cleanup_old_jobs(days=7)

                    logger.info(
                        "Cleanup cycle completed",
                        extra={"deleted_jobs": deleted_count},
                    )

                    # Sleep before next cycle
                    await asyncio.sleep(interval_seconds)

                except asyncio.CancelledError:
                    break

        except Exception as e:
            logger.exception("Cleanup manager error", extra={"error": str(e)})
