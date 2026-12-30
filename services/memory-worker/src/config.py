"""Application configuration and settings for the memory worker."""

import os
from typing import Optional

from pydantic_settings import BaseSettings


class DatabaseSettings(BaseSettings):
    """Database configuration."""

    host: str = os.getenv("DATABASE_HOST", os.getenv("DB_HOST", "localhost"))
    port: int = int(os.getenv("DATABASE_PORT", os.getenv("DB_PORT", 5432)))
    user: str = os.getenv("DATABASE_USER", os.getenv("DB_USER", "postgres"))
    password: str = os.getenv("DATABASE_PASSWORD", os.getenv("DB_PASSWORD", "postgres"))
    database: str = os.getenv("DATABASE_NAME", os.getenv("DB_NAME", "memorytrust"))
    pool_size: int = int(os.getenv("DB_POOL_SIZE", 20))
    max_overflow: int = int(os.getenv("DB_MAX_OVERFLOW", 10))
    echo: bool = os.getenv("DB_ECHO", "false").lower() == "true"
    connection_timeout: int = int(os.getenv("DB_CONNECTION_TIMEOUT", 10))

    @property
    def url(self) -> str:
        """Build database URL."""
        return (
            f"postgresql+psycopg2://{self.user}:{self.password}@"
            f"{self.host}:{self.port}/{self.database}"
        )


class KafkaSettings(BaseSettings):
    """Kafka configuration."""

    bootstrap_servers: list[str] = [os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092")]
    group_id: str = os.getenv("KAFKA_GROUP_ID", "memory-worker-group")
    consumer_timeout_ms: int = int(os.getenv("KAFKA_CONSUMER_TIMEOUT_MS", 5000))
    max_poll_records: int = int(os.getenv("KAFKA_MAX_POLL_RECORDS", 100))
    session_timeout_ms: int = int(os.getenv("KAFKA_SESSION_TIMEOUT_MS", 30000))
    heartbeat_interval_ms: int = int(os.getenv("KAFKA_HEARTBEAT_INTERVAL_MS", 10000))
    request_timeout_ms: int = int(os.getenv("KAFKA_REQUEST_TIMEOUT_MS", 40000))

    # Topic configuration
    topics: dict = {
        "memory_candidate_received": {
            "topic": os.getenv("TOPIC_MEMORY_CANDIDATE_RECEIVED", "memory.candidates.received"),
            "handler": "handle_memory_candidate_received",
        },
        "memory_created": {
            "topic": os.getenv("TOPIC_MEMORY_CREATED", "memory.created"),
            "handler": "handle_memory_created",
        },
        "memory_conflict_detected": {
            "topic": os.getenv("TOPIC_MEMORY_CONFLICT_DETECTED", "memory.conflicts.detected"),
            "handler": "handle_memory_conflict_detected",
        },
        "memory_repair_requested": {
            "topic": os.getenv("TOPIC_MEMORY_REPAIR_REQUESTED", "memory.repairs.requested"),
            "handler": "handle_memory_repair_requested",
        },
        "memory_deletion_requested": {
            "topic": os.getenv("TOPIC_MEMORY_DELETION_REQUESTED", "memory.deletions.requested"),
            "handler": "handle_memory_deletion_requested",
        },
    }

    class Config:
        env_prefix = "KAFKA_"


class RedisSettings(BaseSettings):
    """Redis configuration."""

    host: str = os.getenv("REDIS_HOST", "localhost")
    port: int = int(os.getenv("REDIS_PORT", 6379))
    db: int = int(os.getenv("REDIS_DB", 0))
    password: Optional[str] = os.getenv("REDIS_PASSWORD")
    cache_ttl: int = int(os.getenv("REDIS_CACHE_TTL", 3600))
    max_connections: int = int(os.getenv("REDIS_MAX_CONNECTIONS", 10))
    socket_timeout: int = int(os.getenv("REDIS_SOCKET_TIMEOUT", 5))

    @property
    def url(self) -> str:
        """Build Redis URL."""
        auth = f":{self.password}@" if self.password else ""
        return f"redis://{auth}{self.host}:{self.port}/{self.db}"


class EmbeddingSettings(BaseSettings):
    """Embedding model configuration."""

    model_name: str = os.getenv(
        "EMBEDDING_MODEL", "sentence-transformers/all-MiniLM-L6-v2"
    )
    device: str = os.getenv("EMBEDDING_DEVICE", "cpu")
    batch_size: int = int(os.getenv("EMBEDDING_BATCH_SIZE", 32))
    normalize_embeddings: bool = True
    cache_embeddings: bool = True
    embedding_dimension: int = int(os.getenv("EMBEDDING_DIMENSION", 1536))


class LLMSettings(BaseSettings):
    """LLM configuration for repair and analysis tasks."""

    provider: str = os.getenv("LLM_PROVIDER", "openai")
    model: str = os.getenv("LLM_MODEL", "gpt-3.5-turbo")
    api_key: str = os.getenv("LLM_API_KEY", "")
    temperature: float = float(os.getenv("LLM_TEMPERATURE", 0.7))
    max_tokens: int = int(os.getenv("LLM_MAX_TOKENS", 500))
    timeout: int = int(os.getenv("LLM_TIMEOUT", 30))


class JobSettings(BaseSettings):
    """Job processing configuration."""

    max_retries: int = int(os.getenv("JOB_MAX_RETRIES", 3))
    initial_backoff_seconds: int = int(os.getenv("JOB_INITIAL_BACKOFF", 5))
    max_backoff_seconds: int = int(os.getenv("JOB_MAX_BACKOFF", 300))
    timeout_seconds: int = int(os.getenv("JOB_TIMEOUT", 300))
    dead_letter_queue_topic: str = os.getenv(
        "DEAD_LETTER_QUEUE_TOPIC", "worker.dead-letter-queue"
    )


class Settings(BaseSettings):
    """Application settings."""

    # Application
    app_name: str = "MemoryTrust Worker"
    app_version: str = "0.1.0"
    environment: str = os.getenv("ENVIRONMENT", "development")
    debug: bool = os.getenv("DEBUG", "false").lower() == "true"
    log_level: str = os.getenv("LOG_LEVEL", "INFO")

    # Health check
    health_check_port: int = int(os.getenv("HEALTH_CHECK_PORT", 8001))
    health_check_interval: int = int(os.getenv("HEALTH_CHECK_INTERVAL", 30))

    # Subsystems
    database: DatabaseSettings = DatabaseSettings()
    kafka: KafkaSettings = KafkaSettings()
    redis: RedisSettings = RedisSettings()
    embeddings: EmbeddingSettings = EmbeddingSettings()
    llm: LLMSettings = LLMSettings()
    jobs: JobSettings = JobSettings()

    # Feature flags
    enable_kafka: bool = os.getenv("ENABLE_KAFKA", "true").lower() == "true"
    enable_redis: bool = os.getenv("ENABLE_REDIS", "true").lower() == "true"
    enable_embeddings_cache: bool = os.getenv("ENABLE_EMBEDDINGS_CACHE", "true").lower() == "true"

    # Thresholds and tuning
    conflict_similarity_threshold: float = float(
        os.getenv("CONFLICT_SIMILARITY_THRESHOLD", 0.7)
    )
    trust_score_threshold: float = float(os.getenv("TRUST_SCORE_THRESHOLD", 0.6))

    class Config:
        env_file = ".env"
        case_sensitive = False


def get_settings() -> Settings:
    """Get application settings singleton."""
    return Settings()


settings = get_settings()
