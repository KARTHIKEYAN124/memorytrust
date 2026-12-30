"""Database configuration and session management."""

from contextlib import asynccontextmanager
from typing import AsyncGenerator

from sqlalchemy import text
from sqlalchemy.ext.asyncio import AsyncSession, create_async_engine
from sqlalchemy.orm import declarative_base, sessionmaker

from src.config import settings
from src.logger import get_logger

logger = get_logger(__name__)

Base = declarative_base()


class Database:
    """Database connection manager."""

    def __init__(self):
        """Initialize database manager."""
        self.session_factory = None
        self._async_engine = None

    async def initialize(self) -> None:
        """Initialize database connection."""
        logger.info(
            "Initializing database connection",
            extra={"host": settings.database.host, "database": settings.database.database},
        )

        try:
            if self._async_engine is None:
                # Create async engine
                self._async_engine = create_async_engine(
                    settings.database.url.replace(
                        "postgresql+psycopg2://", "postgresql+asyncpg://"
                    ).replace("postgresql://", "postgresql+asyncpg://"),
                    echo=settings.database.echo,
                    pool_size=settings.database.pool_size,
                    max_overflow=settings.database.max_overflow,
                    connect_args={"timeout": settings.database.connection_timeout},
                )
            async with self._async_engine.connect() as connection:
                await connection.execute(text("SELECT 1"))

            # Create session factory
            self.session_factory = sessionmaker(
                self._async_engine, class_=AsyncSession, expire_on_commit=False
            )

            logger.info("Database connection initialized successfully")
        except Exception as e:
            logger.exception("Failed to initialize database", extra={"error": str(e)})
            raise

    async def close(self) -> None:
        """Close database connection."""
        if self._async_engine:
            await self._async_engine.dispose()
            logger.info("Database connection closed")

    @asynccontextmanager
    async def get_session(self) -> AsyncGenerator[AsyncSession, None]:
        """Get a database session.

        Yields:
            AsyncSession: Database session.

        Raises:
            RuntimeError: If database is not initialized.
        """
        if not self.session_factory:
            raise RuntimeError("Database not initialized")

        session = self.session_factory()
        try:
            yield session
        except Exception as e:
            await session.rollback()
            logger.exception("Database session error", extra={"error": str(e)})
            raise
        finally:
            await session.close()


# Global database instance
db = Database()


async def get_db() -> AsyncGenerator[AsyncSession, None]:
    """Dependency for getting database session."""
    async with db.get_session() as session:
        yield session
