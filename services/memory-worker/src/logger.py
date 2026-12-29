"""Structured logging configuration with correlation IDs."""

import contextvars
import json
import logging
import sys
import uuid
from datetime import datetime
from typing import Any, Optional

import structlog
from pythonjsonlogger import jsonlogger

from src.config import settings

# Context variable for correlation ID
correlation_id_context: contextvars.ContextVar[str] = contextvars.ContextVar(
    "correlation_id", default=""
)

# Context variable for operation ID (for idempotent operations)
operation_id_context: contextvars.ContextVar[str] = contextvars.ContextVar(
    "operation_id", default=""
)


def get_correlation_id() -> str:
    """Get the current correlation ID."""
    correlation_id = correlation_id_context.get()
    if not correlation_id:
        correlation_id = str(uuid.uuid4())
        correlation_id_context.set(correlation_id)
    return correlation_id


def set_correlation_id(correlation_id: str) -> None:
    """Set a specific correlation ID."""
    correlation_id_context.set(correlation_id)


def get_operation_id() -> str:
    """Get the current operation ID."""
    return operation_id_context.get()


def set_operation_id(operation_id: str) -> None:
    """Set a specific operation ID."""
    operation_id_context.set(operation_id)


class CorrelationIdFilter(logging.Filter):
    """Filter that adds correlation ID and operation ID to log records."""

    def filter(self, record: logging.LogRecord) -> bool:
        """Add IDs to record."""
        record.correlation_id = get_correlation_id()
        record.operation_id = get_operation_id()
        record.timestamp = datetime.utcnow().isoformat()
        return True


class JSONFormatter(jsonlogger.JsonFormatter):
    """Custom JSON formatter with additional fields."""

    def add_fields(
        self,
        log_record: dict[str, Any],
        record: logging.LogRecord,
        message_dict: dict[str, Any],
    ) -> None:
        """Add custom fields to log record."""
        super().add_fields(log_record, record, message_dict)
        log_record["correlation_id"] = getattr(record, "correlation_id", "")
        log_record["operation_id"] = getattr(record, "operation_id", "")
        log_record["timestamp"] = getattr(record, "timestamp", datetime.utcnow().isoformat())
        log_record["service"] = settings.app_name
        log_record["environment"] = settings.environment
        log_record["version"] = settings.app_version


def configure_logging() -> None:
    """Configure structured logging for the application."""
    # Remove existing handlers
    root_logger = logging.getLogger()
    for handler in root_logger.handlers[:]:
        root_logger.removeHandler(handler)

    # Create console handler
    console_handler = logging.StreamHandler(sys.stdout)
    console_handler.addFilter(CorrelationIdFilter())

    # Set formatter based on environment
    if settings.environment == "production":
        formatter = JSONFormatter(
            fmt=(
                "%(timestamp)s %(name)s %(levelname)s %(message)s "
                "%(correlation_id)s %(operation_id)s"
            )
        )
    else:
        formatter = logging.Formatter(
            fmt=(
                "%(asctime)s - %(name)s - %(levelname)s - "
                "[%(correlation_id)s] [%(operation_id)s] - %(message)s"
            ),
            datefmt="%Y-%m-%d %H:%M:%S",
        )

    console_handler.setFormatter(formatter)

    # Configure root logger
    log_level = getattr(logging, settings.log_level.upper(), logging.INFO)
    root_logger.setLevel(log_level)
    root_logger.addHandler(console_handler)

    # Configure structlog
    structlog.configure(
        processors=[
            structlog.stdlib.filter_by_level,
            structlog.stdlib.add_logger_name,
            structlog.stdlib.add_log_level,
            structlog.stdlib.PositionalArgumentsFormatter(),
            structlog.processors.TimeStamper(fmt="iso"),
            structlog.processors.StackInfoRenderer(),
            structlog.processors.format_exc_info,
            structlog.processors.UnicodeDecoder(),
            structlog.processors.JSONRenderer(),
        ],
        context_class=dict,
        logger_factory=structlog.stdlib.LoggerFactory(),
        cache_logger_on_first_use=True,
    )


def get_logger(name: str) -> logging.Logger:
    """Get a logger instance."""
    return logging.getLogger(name)


def log_with_context(
    logger: logging.Logger,
    level: str,
    message: str,
    **kwargs: Any,
) -> None:
    """Log a message with correlation context."""
    extra = {
        "correlation_id": get_correlation_id(),
        "operation_id": get_operation_id(),
        **kwargs,
    }
    log_method = getattr(logger, level.lower(), logger.info)
    log_method(message, extra=extra)


# Configure logging on import
configure_logging()
