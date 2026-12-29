"""Kafka consumer for async events."""

import json
import logging
import threading
from typing import Callable, Optional

from kafka import KafkaConsumer
from kafka.errors import KafkaError

from src.config import settings
from src.logger import get_logger, set_correlation_id

logger = get_logger(__name__)


class MemoryTrustKafkaConsumer:
    """Kafka consumer for MemoryTrust AI Engine events."""

    def __init__(self):
        """Initialize Kafka consumer."""
        self.enabled = settings.enable_kafka
        self.consumer: Optional[KafkaConsumer] = None
        self.running = False
        self.consumer_thread: Optional[threading.Thread] = None
        self.handlers: dict[str, Callable] = {}

        if self.enabled:
            self._init_consumer()

    def _init_consumer(self) -> None:
        """Initialize Kafka consumer connection."""
        try:
            bootstrap_servers = settings.kafka.bootstrap_servers
            group_id = settings.kafka.group_id

            logger.info(f"Initializing Kafka consumer (servers: {bootstrap_servers})")

            self.consumer = KafkaConsumer(
                bootstrap_servers=bootstrap_servers,
                group_id=group_id,
                auto_offset_reset="earliest",
                enable_auto_commit=True,
                max_poll_records=settings.kafka.max_poll_records,
                value_deserializer=lambda m: json.loads(m.decode("utf-8")),
                consumer_timeout_ms=settings.kafka.consumer_timeout_ms,
            )

            logger.info("Kafka consumer initialized successfully")
        except Exception as e:
            logger.error(f"Failed to initialize Kafka consumer: {str(e)}", exc_info=True)
            self.enabled = False

    def register_handler(self, event_type: str, handler: Callable[[dict], None]) -> None:
        """Register a handler for a specific event type."""
        self.handlers[event_type] = handler
        logger.info(f"Registered handler for event type: {event_type}")

    def subscribe_to_topics(self, topics: Optional[list[str]] = None) -> None:
        """Subscribe to Kafka topics."""
        if not self.enabled or not self.consumer:
            logger.warning("Kafka consumer not enabled, skipping subscription")
            return

        topics_to_subscribe = topics or list(settings.kafka.topics.values())

        try:
            self.consumer.subscribe(topics_to_subscribe)
            logger.info(f"Subscribed to topics: {topics_to_subscribe}")
        except Exception as e:
            logger.error(f"Failed to subscribe to topics: {str(e)}", exc_info=True)

    def start(self) -> None:
        """Start consuming messages in background thread."""
        if not self.enabled:
            logger.warning("Kafka consumer not enabled")
            return

        if self.running:
            logger.warning("Kafka consumer already running")
            return

        self.running = True
        self.consumer_thread = threading.Thread(target=self._consume_messages, daemon=True)
        self.consumer_thread.start()
        logger.info("Kafka consumer started")

    def stop(self) -> None:
        """Stop consuming messages."""
        if not self.running:
            return

        self.running = False

        if self.consumer_thread:
            self.consumer_thread.join(timeout=5)

        if self.consumer:
            self.consumer.close()

        logger.info("Kafka consumer stopped")

    def _consume_messages(self) -> None:
        """Consume messages from Kafka."""
        if not self.consumer:
            return

        logger.info("Starting message consumption loop")

        try:
            for message in self.consumer:
                if not self.running:
                    break

                try:
                    self._handle_message(message)
                except Exception as e:
                    logger.error(f"Error handling message: {str(e)}", exc_info=True)

        except KafkaError as e:
            logger.error(f"Kafka error: {str(e)}", exc_info=True)
        except Exception as e:
            logger.error(f"Unexpected error in consumption loop: {str(e)}", exc_info=True)
        finally:
            logger.info("Message consumption loop ended")

    def _handle_message(self, message) -> None:
        """Handle a single Kafka message."""
        try:
            topic = message.topic
            value = message.value

            # Extract correlation ID if available
            correlation_id = value.get("correlation_id")
            if correlation_id:
                set_correlation_id(correlation_id)

            # Determine event type from topic or message
            event_type = value.get("event_type") or self._infer_event_type(topic)

            logger.info(
                f"Received Kafka message: topic={topic}, event_type={event_type}",
                extra={"correlation_id": correlation_id},
            )

            # Call registered handler
            if event_type in self.handlers:
                handler = self.handlers[event_type]
                handler(value)
            else:
                logger.warning(f"No handler registered for event type: {event_type}")

        except Exception as e:
            logger.error(f"Error processing message: {str(e)}", exc_info=True)

    def _infer_event_type(self, topic: str) -> str:
        """Infer event type from topic name."""
        # Map topics to event types
        topic_to_event = {
            settings.kafka.topics.get("memory_candidate_received"): "MemoryCandidateReceived",
            settings.kafka.topics.get("contradiction_detected"): "ContradictionDetected",
            settings.kafka.topics.get("repair_requested"): "RepairRequested",
        }

        return topic_to_event.get(topic, "UnknownEvent")


# Global consumer instance
kafka_consumer: Optional[MemoryTrustKafkaConsumer] = None


def init_kafka_consumer() -> None:
    """Initialize global Kafka consumer."""
    global kafka_consumer
    kafka_consumer = MemoryTrustKafkaConsumer()


def get_kafka_consumer() -> Optional[MemoryTrustKafkaConsumer]:
    """Get global Kafka consumer instance."""
    return kafka_consumer


def register_event_handlers(consumer: MemoryTrustKafkaConsumer) -> None:
    """Register all event handlers."""

    def handle_memory_candidate(event: dict) -> None:
        """Handle MemoryCandidateReceived event."""
        logger.info(f"Processing memory candidate: {event.get('memory_id')}")
        # In production, would process the memory candidate

    def handle_contradiction_detected(event: dict) -> None:
        """Handle ContradictionDetected event."""
        logger.info(f"Processing contradiction: {event.get('contradiction_id')}")
        # In production, would process the contradiction

    def handle_repair_requested(event: dict) -> None:
        """Handle RepairRequested event."""
        logger.info(f"Processing repair request: {event.get('repair_id')}")
        # In production, would process the repair request

    consumer.register_handler("MemoryCandidateReceived", handle_memory_candidate)
    consumer.register_handler("ContradictionDetected", handle_contradiction_detected)
    consumer.register_handler("RepairRequested", handle_repair_requested)
