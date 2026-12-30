"""Redis caching service."""

import json
import logging
from typing import Any, Optional

from redis import asyncio as aioredis

from src.config import settings
from src.logger import get_logger

logger = get_logger(__name__)


class CacheService:
    """Service for distributed caching with Redis."""

    def __init__(self):
        """Initialize cache service."""
        self.redis_client: Optional[aioredis.Redis] = None

    async def initialize(self) -> None:
        """Initialize Redis connection."""
        logger.info(
            "Initializing cache service",
            extra={"host": settings.redis.host, "port": settings.redis.port},
        )
        try:
            self.redis_client = await aioredis.from_url(
                settings.redis.url,
                encoding="utf8",
                decode_responses=True,
                max_connections=settings.redis.max_connections,
                socket_timeout=settings.redis.socket_timeout,
            )
            await self.redis_client.ping()
            logger.info("Cache service initialized")
        except Exception as e:
            logger.exception("Failed to initialize cache service", extra={"error": str(e)})
            raise

    async def cleanup(self) -> None:
        """Close Redis connection."""
        if self.redis_client:
            await self.redis_client.close()
        logger.info("Cache service cleaned up")

    async def get(self, key: str) -> Optional[Any]:
        """Get value from cache.

        Args:
            key: Cache key.

        Returns:
            Cached value or None.
        """
        if not self.redis_client:
            raise RuntimeError("Cache service not initialized")

        try:
            value = await self.redis_client.get(key)
            if value:
                return json.loads(value)
            return None
        except Exception as e:
            logger.warning("Error getting cache", extra={"key": key, "error": str(e)})
            return None

    async def set(self, key: str, value: Any, ttl: Optional[int] = None) -> None:
        """Set value in cache.

        Args:
            key: Cache key.
            value: Value to cache.
            ttl: Time to live in seconds.
        """
        if not self.redis_client:
            raise RuntimeError("Cache service not initialized")

        try:
            serialized = json.dumps(value)
            if ttl:
                await self.redis_client.setex(key, ttl, serialized)
            else:
                await self.redis_client.set(key, serialized)
        except Exception as e:
            logger.warning(
                "Error setting cache",
                extra={"key": key, "ttl": ttl, "error": str(e)},
            )

    async def delete(self, key: str) -> None:
        """Delete value from cache.

        Args:
            key: Cache key.
        """
        if not self.redis_client:
            raise RuntimeError("Cache service not initialized")

        try:
            await self.redis_client.delete(key)
        except Exception as e:
            logger.warning("Error deleting cache", extra={"key": key, "error": str(e)})

    async def invalidate_pattern(self, pattern: str) -> int:
        """Invalidate cache keys matching a pattern.

        Args:
            pattern: Key pattern (supports wildcards).

        Returns:
            int: Number of keys deleted.
        """
        if not self.redis_client:
            raise RuntimeError("Cache service not initialized")

        try:
            cursor = 0
            deleted_count = 0

            while True:
                cursor, keys = await self.redis_client.scan(cursor, match=pattern)
                if keys:
                    deleted_count += await self.redis_client.delete(*keys)
                if cursor == 0:
                    break

            logger.debug(
                "Cache invalidated",
                extra={"pattern": pattern, "deleted_count": deleted_count},
            )
            return deleted_count

        except Exception as e:
            logger.warning(
                "Error invalidating cache",
                extra={"pattern": pattern, "error": str(e)},
            )
            return 0

    async def exists(self, key: str) -> bool:
        """Check if key exists in cache.

        Args:
            key: Cache key.

        Returns:
            bool: True if key exists.
        """
        if not self.redis_client:
            raise RuntimeError("Cache service not initialized")

        try:
            return await self.redis_client.exists(key) > 0
        except Exception as e:
            logger.warning("Error checking cache existence", extra={"key": key, "error": str(e)})
            return False

    async def incr(self, key: str, amount: int = 1) -> int:
        """Increment a counter in cache.

        Args:
            key: Cache key.
            amount: Amount to increment.

        Returns:
            int: New value.
        """
        if not self.redis_client:
            raise RuntimeError("Cache service not initialized")

        try:
            return await self.redis_client.incrby(key, amount)
        except Exception as e:
            logger.warning(
                "Error incrementing cache",
                extra={"key": key, "amount": amount, "error": str(e)},
            )
            raise


# Global cache service instance
cache_service = CacheService()
