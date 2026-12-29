#!/usr/bin/env python
"""
MemoryTrust Memory Worker - Main Entry Point

Background worker for processing memory events from Kafka:
- MemoryCandidateReceived: Extract embeddings, classify, validate
- MemoryCreated: Index vectors, build graph relationships
- MemoryConflictDetected: Analyze and validate conflicts
- MemoryRepairRequested: Coordinate repair workflow
- MemoryDeletionRequested: Process deletion, invalidate caches

Implements durable job processing with transactional outbox pattern,
error handling with dead-letter queue support, and idempotent operations.
"""

import asyncio
import logging
import signal
import sys
from contextlib import asynccontextmanager

from src.config import settings
from src.logger import configure_logging, get_logger
from src.worker import MemoryWorker

# Configure logging
configure_logging()
logger = get_logger(__name__)


class WorkerShutdownHandler:
    """Handles graceful shutdown of the worker."""

    def __init__(self, worker: MemoryWorker):
        """Initialize shutdown handler.

        Args:
            worker: The MemoryWorker instance to shutdown.
        """
        self.worker = worker
        self.shutdown_event = asyncio.Event()

    def handle_signal(self, signum: int, frame) -> None:
        """Handle shutdown signals.

        Args:
            signum: Signal number.
            frame: Current stack frame.
        """
        signal_name = signal.Signals(signum).name
        logger.info(f"Received signal: {signal_name}")
        self.shutdown_event.set()

    async def wait_for_shutdown(self) -> None:
        """Wait for shutdown event."""
        await self.shutdown_event.wait()


async def main() -> None:
    """Main entry point for the worker."""
    logger.info(
        "Starting MemoryTrust Worker",
        extra={
            "version": settings.app_version,
            "environment": settings.environment,
            "log_level": settings.log_level,
        },
    )

    worker = None
    shutdown_handler = None

    try:
        # Initialize worker
        worker = MemoryWorker(settings)
        await worker.initialize()

        # Setup signal handlers
        shutdown_handler = WorkerShutdownHandler(worker)
        signal.signal(signal.SIGTERM, shutdown_handler.handle_signal)
        signal.signal(signal.SIGINT, shutdown_handler.handle_signal)

        # Start health check server
        health_task = asyncio.create_task(worker.start_health_check_server())

        # Start consumer groups
        consumer_tasks = []
        for topic_name, topic_config in settings.kafka.topics.items():
            task = asyncio.create_task(
                worker.consume_events(topic_config["topic"], topic_config["handler"])
            )
            consumer_tasks.append(task)

        # Wait for shutdown signal
        await shutdown_handler.wait_for_shutdown()

        logger.info("Initiating graceful shutdown...")

        # Cancel all running tasks
        health_task.cancel()
        for task in consumer_tasks:
            task.cancel()

        # Wait for cancellation with timeout
        try:
            await asyncio.wait_for(
                asyncio.gather(health_task, *consumer_tasks, return_exceptions=True),
                timeout=30.0,
            )
        except asyncio.TimeoutError:
            logger.warning("Shutdown timeout exceeded, forcing termination")

    except Exception as e:
        logger.exception("Worker crashed", extra={"error": str(e)})
        sys.exit(1)

    finally:
        # Cleanup
        if worker:
            try:
                await worker.cleanup()
                logger.info("Worker cleanup completed")
            except Exception as e:
                logger.exception("Error during worker cleanup", extra={"error": str(e)})

    logger.info("Worker shutdown complete")
    sys.exit(0)


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        logger.info("Worker interrupted by user")
        sys.exit(0)
    except Exception as e:
        logger.exception("Fatal error in main", extra={"error": str(e)})
        sys.exit(1)
