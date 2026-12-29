"""
Pytest configuration and fixtures for MemoryTrust tests.
"""

import os
import logging
from typing import Generator

import pytest
import psycopg2
import redis
from kafka import KafkaProducer, KafkaConsumer
import httpx


# Configure logging
logging.basicConfig(
    level=logging.DEBUG,
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)


# Session-scoped fixtures

@pytest.fixture(scope="session")
def postgres_connection() -> Generator:
    """Create a PostgreSQL connection for the test session."""
    try:
        conn = psycopg2.connect(
            host=os.getenv("POSTGRES_HOST", "localhost"),
            port=int(os.getenv("POSTGRES_PORT", 5432)),
            database=os.getenv("POSTGRES_DB", "memorytrust_test"),
            user=os.getenv("POSTGRES_USER", "postgres"),
            password=os.getenv("POSTGRES_PASSWORD", "postgres"),
            timeout=10,
        )
        logger.info("Connected to PostgreSQL")
        yield conn
        conn.close()
        logger.info("Disconnected from PostgreSQL")
    except Exception as e:
        logger.error(f"Failed to connect to PostgreSQL: {e}")
        yield None


@pytest.fixture(scope="session")
def redis_client() -> Generator:
    """Create a Redis client for the test session."""
    try:
        client = redis.Redis(
            host=os.getenv("REDIS_HOST", "localhost"),
            port=int(os.getenv("REDIS_PORT", 6379)),
            decode_responses=True,
            socket_timeout=10,
        )
        client.ping()
        logger.info("Connected to Redis")
        yield client
        client.close()
        logger.info("Disconnected from Redis")
    except Exception as e:
        logger.error(f"Failed to connect to Redis: {e}")
        yield None


@pytest.fixture(scope="session")
def kafka_producer() -> Generator:
    """Create a Kafka producer for the test session."""
    try:
        producer = KafkaProducer(
            bootstrap_servers=[
                os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092")
            ],
            value_serializer=lambda v: str(v).encode("utf-8"),
        )
        logger.info("Connected to Kafka Producer")
        yield producer
        producer.close()
        logger.info("Disconnected from Kafka Producer")
    except Exception as e:
        logger.error(f"Failed to connect to Kafka: {e}")
        yield None


@pytest.fixture(scope="session")
def kafka_consumer() -> Generator:
    """Create a Kafka consumer for the test session."""
    try:
        consumer = KafkaConsumer(
            bootstrap_servers=[
                os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092")
            ],
            value_deserializer=lambda m: m.decode("utf-8"),
        )
        logger.info("Connected to Kafka Consumer")
        yield consumer
        consumer.close()
        logger.info("Disconnected from Kafka Consumer")
    except Exception as e:
        logger.error(f"Failed to connect to Kafka Consumer: {e}")
        yield None


@pytest.fixture(scope="session")
def api_client() -> Generator:
    """Create an HTTP client for API tests."""
    base_url = os.getenv("API_URL", "http://localhost:8081/api")
    token = os.getenv("API_TOKEN", "test-token")

    client = httpx.Client(
        base_url=base_url,
        headers={"Authorization": f"Bearer {token}"},
        timeout=30.0,
    )
    logger.info(f"API client initialized: {base_url}")
    yield client
    client.close()


# Function-scoped fixtures

@pytest.fixture
def clean_database(postgres_connection) -> None:
    """Clean up database before each test."""
    if postgres_connection is None:
        yield
        return

    try:
        cursor = postgres_connection.cursor()
        # Disable constraints temporarily
        cursor.execute("SET session_replication_role = 'replica'")

        # Get all tables
        cursor.execute("""
            SELECT tablename FROM pg_tables
            WHERE schemaname = 'public'
        """)
        tables = cursor.fetchall()

        # Truncate all tables
        for table in tables:
            cursor.execute(f"TRUNCATE TABLE {table[0]} CASCADE")

        # Re-enable constraints
        cursor.execute("SET session_replication_role = 'origin'")
        postgres_connection.commit()

        logger.info("Database cleaned")
        yield

    except Exception as e:
        logger.error(f"Failed to clean database: {e}")
        yield
    finally:
        try:
            cursor.close()
        except:
            pass


@pytest.fixture
def clean_redis(redis_client) -> None:
    """Clean Redis before each test."""
    if redis_client is None:
        yield
        return

    try:
        redis_client.flushdb()
        logger.info("Redis flushed")
        yield
        redis_client.flushdb()
    except Exception as e:
        logger.error(f"Failed to clean Redis: {e}")
        yield


@pytest.fixture
def test_token() -> str:
    """Provide a test authentication token."""
    return os.getenv("API_TOKEN", "test-token")


@pytest.fixture
def test_user() -> dict:
    """Provide test user credentials."""
    return {
        "email": "test@memorytrust.local",
        "password": "testpassword123",
        "id": "test-user-id",
        "tenant_id": "test-tenant",
    }


@pytest.fixture
def test_tenant() -> dict:
    """Provide test tenant information."""
    return {
        "id": "test-tenant",
        "name": "Test Tenant",
        "api_key": "test-api-key",
    }


# Hooks

def pytest_configure(config):
    """Configure pytest."""
    # Register custom markers
    config.addinivalue_line(
        "markers", "integration: marks tests as integration tests"
    )
    config.addinivalue_line(
        "markers", "security: marks tests as security tests"
    )
    config.addinivalue_line(
        "markers", "performance: marks tests as performance tests"
    )
    config.addinivalue_line(
        "markers", "slow: marks tests as slow"
    )


def pytest_collection_modifyitems(config, items):
    """Modify test collection."""
    # Add markers based on test module location
    for item in items:
        if "integration" in str(item.fspath):
            item.add_marker(pytest.mark.integration)
        elif "security" in str(item.fspath):
            item.add_marker(pytest.mark.security)
        elif "performance" in str(item.fspath):
            item.add_marker(pytest.mark.performance)


def pytest_runtest_logreport(report):
    """Log test results."""
    if report.when == "call":
        if report.outcome == "passed":
            logger.debug(f"✓ {report.nodeid}")
        elif report.outcome == "failed":
            logger.error(f"✗ {report.nodeid}")
        elif report.outcome == "skipped":
            logger.info(f"⊘ {report.nodeid}")
