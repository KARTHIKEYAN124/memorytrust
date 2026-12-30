"""Application configuration and settings."""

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

    @property
    def url(self) -> str:
        """Build database URL."""
        return f"postgresql+psycopg2://{self.user}:{self.password}@{self.host}:{self.port}/{self.database}"


class KafkaSettings(BaseSettings):
    """Kafka configuration."""

    bootstrap_servers: list[str] = [os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092")]
    group_id: str = "ai-engine-consumer-group"
    topics: dict[str, str] = {
        "memory_candidate_received": "memory.candidates.received",
        "contradiction_detected": "memory.contradictions.detected",
        "repair_requested": "memory.repairs.requested",
    }
    consumer_timeout_ms: int = 5000
    max_poll_records: int = 100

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


class LLMSettings(BaseSettings):
    """LLM configuration."""

    provider: str = os.getenv("LLM_PROVIDER", "openai")
    model: str = os.getenv("LLM_MODEL", "gpt-3.5-turbo")
    api_key: str = os.getenv("LLM_API_KEY", "")
    temperature: float = float(os.getenv("LLM_TEMPERATURE", 0.7))
    max_tokens: int = int(os.getenv("LLM_MAX_TOKENS", 500))
    timeout: int = int(os.getenv("LLM_TIMEOUT", 30))


class Settings(BaseSettings):
    """Application settings."""

    # Application
    app_name: str = "MemoryTrust AI Engine"
    app_version: str = "0.1.0"
    environment: str = os.getenv("ENVIRONMENT", "development")
    debug: bool = os.getenv("DEBUG", "false").lower() == "true"
    log_level: str = os.getenv("LOG_LEVEL", "INFO")

    # API
    api_prefix: str = "/api/v1"
    api_title: str = "MemoryTrust AI Engine API"
    api_description: str = "Semantic understanding, contradiction detection, and trust scoring"
    api_version: str = "0.1.0"

    # CORS
    cors_origins: list[str] = ["*"]
    cors_credentials: bool = True
    cors_methods: list[str] = ["*"]
    cors_headers: list[str] = ["*"]

    # Subsystems
    database: DatabaseSettings = DatabaseSettings()
    kafka: KafkaSettings = KafkaSettings()
    redis: RedisSettings = RedisSettings()
    embeddings: EmbeddingSettings = EmbeddingSettings()
    llm: LLMSettings = LLMSettings()

    # Feature flags
    enable_kafka: bool = os.getenv("ENABLE_KAFKA", "true").lower() == "true"
    enable_redis: bool = os.getenv("ENABLE_REDIS", "true").lower() == "true"
    enable_embeddings_cache: bool = True

    # Thresholds and tuning
    contradiction_threshold: float = 0.6
    trust_score_weights: dict[str, float] = {
        "source_credibility": 0.3,
        "consistency": 0.3,
        "evidence_quality": 0.2,
        "temporal_recency": 0.1,
        "corroboration": 0.1,
    }

    class Config:
        env_file = ".env"
        case_sensitive = False


def get_settings() -> Settings:
    """Get application settings singleton."""
    return Settings()


settings = get_settings()
