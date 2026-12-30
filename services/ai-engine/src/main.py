"""Main FastAPI application entry point."""

import logging
from contextlib import asynccontextmanager
from datetime import datetime

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from src.api.endpoints import init_services, router as api_router
from src.config import settings
from src.database import init_db
from src.kafka_consumer import init_kafka_consumer, get_kafka_consumer, register_event_handlers
from src.logger import configure_logging, get_correlation_id, set_correlation_id

logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Handle application startup and shutdown."""
    # Startup
    logger.info("Starting MemoryTrust AI Engine...")

    try:
        # Initialize database
        init_db()
        logger.info("Database initialized")

        # Initialize services
        init_services()
        logger.info("Core services initialized")

        # Initialize Kafka consumer
        init_kafka_consumer()
        kafka_consumer = get_kafka_consumer()
        if kafka_consumer and kafka_consumer.enabled:
            register_event_handlers(kafka_consumer)
            kafka_consumer.subscribe_to_topics()
            kafka_consumer.start()
            logger.info("Kafka consumer started")

        logger.info("MemoryTrust AI Engine started successfully")
    except Exception as e:
        logger.error(f"Failed to start application: {str(e)}", exc_info=True)
        raise

    yield

    # Shutdown
    logger.info("Shutting down MemoryTrust AI Engine...")

    try:
        kafka_consumer = get_kafka_consumer()
        if kafka_consumer:
            kafka_consumer.stop()
            logger.info("Kafka consumer stopped")

        logger.info("MemoryTrust AI Engine shut down successfully")
    except Exception as e:
        logger.error(f"Error during shutdown: {str(e)}", exc_info=True)


def create_app() -> FastAPI:
    """Create and configure FastAPI application."""
    # Configure logging
    configure_logging()
    init_services()

    # Create app
    app = FastAPI(
        title=settings.api_title,
        description=settings.api_description,
        version=settings.api_version,
        lifespan=lifespan,
    )

    # Add CORS middleware
    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origins,
        allow_credentials=settings.cors_credentials,
        allow_methods=settings.cors_methods,
        allow_headers=settings.cors_headers,
    )

    # Add correlation ID middleware
    @app.middleware("http")
    async def add_correlation_id_middleware(request: Request, call_next):
        """Extract and set correlation ID for each request."""
        correlation_id = request.headers.get("X-Correlation-ID")
        if correlation_id:
            set_correlation_id(correlation_id)

        response = await call_next(request)
        response.headers["X-Correlation-ID"] = get_correlation_id()
        return response

    # Add error handling middleware
    @app.middleware("http")
    async def error_handling_middleware(request: Request, call_next):
        """Global error handling middleware."""
        try:
            response = await call_next(request)
            return response
        except Exception as e:
            logger.error(
                f"Unhandled error in {request.method} {request.url.path}: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )

            return JSONResponse(
                status_code=500,
                content={
                    "error": "Internal Server Error",
                    "message": "An unexpected error occurred",
                    "correlation_id": get_correlation_id(),
                    "timestamp": datetime.utcnow().isoformat(),
                },
            )

    # Include API router
    app.include_router(api_router)

    logger.info("FastAPI application created")

    return app


# Create app instance
app = create_app()


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(
        "src.main:app",
        host="0.0.0.0",
        port=8000,
        reload=settings.debug,
        log_level=settings.log_level.lower(),
    )
