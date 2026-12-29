"""Kafka consumer and producer client."""

import asyncio
import json
import logging
from typing import Callable, Optional

from kafka import KafkaConsumer, KafkaProducer
from kafka.errors import KafkaError

from src.config import settings
from src.logger import get_logger

logger = get_logger(__name__)


class KafkaClient:
    """Kafka client for consuming and producing messages."""

    def __init__(self):
        """Initialize Kafka client."""
        self.consumer = None
        self.producer = None
        self._running = False

    def initialize(self) -> None:
        """Initialize Kafka connections."""
        logger.info(
            "Initializing Kafka client",
            extra={"bootstrap_servers": settings.kafka.bootstrap_servers},
        )

        try:
            # Initialize producer
            self.producer = KafkaProducer(
                bootstrap_servers=settings.kafka.bootstrap_servers,
                value_serializer=lambda v: json.dumps(v).encode("utf-8"),
                request_timeout_ms=settings.kafka.request_timeout_ms,
                retries=3,
            )

            logger.info("Kafka client initialized successfully")
        except Exception as e:
            logger.exception("Failed to initialize Kafka client", extra={"error": str(e)})
            raise

    def close(self) -> None:
        """Close Kafka connections."""
        if self.producer:
            self.producer.close()
        logger.info("Kafka client closed")

    def create_consumer(self, topic: str) -> KafkaConsumer:
        """Create a Kafka consumer for a topic.

        Args:
            topic: Topic to consume from.

        Returns:
            KafkaConsumer: Configured Kafka consumer.
        """
        consumer = KafkaConsumer(
            topic,
            bootstrap_servers=settings.kafka.bootstrap_servers,
            group_id=settings.kafka.group_id,
            value_deserializer=lambda m: json.loads(m.decode("utf-8")),
            auto_offset_reset="earliest",
            enable_auto_commit=False,
            consumer_timeout_ms=settings.kafka.consumer_timeout_ms,
            session_timeout_ms=settings.kafka.session_timeout_ms,
            heartbeat_interval_ms=settings.kafka.heartbeat_interval_ms,
            request_timeout_ms=settings.kafka.request_timeout_ms,
            max_poll_records=settings.kafka.max_poll_records,
        )
        return consumer

    def send_message(
        self, topic: str, message: dict, key: Optional[str] = None
    ) -> None:
        """Send a message to Kafka.

        Args:
            topic: Topic to send to.
            message: Message payload.
            key: Optional message key for partitioning.
        """
        if not self.producer:
            raise RuntimeError("Kafka producer not initialized")

        try:
            future = self.producer.send(topic, value=message, key=key.encode() if key else None)
            record_metadata = future.get(timeout=10)
            logger.debug(
                "Message sent to Kafka",
                extra={
                    "topic": record_metadata.topic,
                    "partition": record_metadata.partition,
                    "offset": record_metadata.offset,
                },
            )
        except Exception as e:
            logger.exception("Failed to send message to Kafka", extra={"error": str(e)})
            raise

    def send_to_dead_letter_queue(self, event: dict, error: str) -> None:
        """Send a message to the dead letter queue.

        Args:
            event: Event that failed processing.
            error: Error message.
        """
        dlq_message = {
            "original_event": event,
            "error": error,
            "timestamp": datetime.utcnow().isoformat(),
        }
        self.send_message(settings.jobs.dead_letter_queue_topic, dlq_message, key=event.get("event_id"))


# Global Kafka client instance
kafka_client = KafkaClient()


from datetime import datetime
