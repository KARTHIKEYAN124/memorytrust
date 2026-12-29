"""Pytest configuration and fixtures."""

import os
from typing import Generator

import pytest
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker, Session
from sqlalchemy.pool import StaticPool

from src.database import Base
from src.main import create_app
from src.services import (
    EmbeddingService,
    ContradictionDetector,
    MemoryRepairEngine,
    ProvenanceAnalyzer,
    TrustCalculator,
)
from fastapi.testclient import TestClient


# Configure test database
SQLALCHEMY_TEST_DATABASE_URL = "sqlite:///:memory:"


@pytest.fixture(scope="session")
def engine():
    """Create test database engine."""
    engine = create_engine(
        SQLALCHEMY_TEST_DATABASE_URL,
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )

    Base.metadata.create_all(bind=engine)
    yield engine
    Base.metadata.drop_all(bind=engine)


@pytest.fixture(scope="function")
def db_session(engine) -> Generator[Session, None, None]:
    """Create test database session."""
    connection = engine.connect()
    transaction = connection.begin()
    session = sessionmaker(autocommit=False, autoflush=False, bind=connection)()

    yield session

    session.close()
    transaction.rollback()
    connection.close()


@pytest.fixture(scope="session")
def embedding_service():
    """Create embedding service for tests."""
    try:
        return EmbeddingService()
    except Exception:
        pytest.skip("Embedding service not available")


@pytest.fixture(scope="function")
def contradiction_detector(embedding_service):
    """Create contradiction detector for tests."""
    return ContradictionDetector(embedding_service)


@pytest.fixture(scope="function")
def memory_repair_engine(embedding_service):
    """Create memory repair engine for tests."""
    return MemoryRepairEngine(embedding_service)


@pytest.fixture(scope="function")
def provenance_analyzer():
    """Create provenance analyzer for tests."""
    return ProvenanceAnalyzer()


@pytest.fixture(scope="function")
def trust_calculator():
    """Create trust calculator for tests."""
    return TrustCalculator()


@pytest.fixture(scope="function")
def client(db_session) -> TestClient:
    """Create FastAPI test client."""
    app = create_app()

    # Override database dependency
    def override_get_db():
        return db_session

    from src.database import get_db

    app.dependency_overrides[get_db] = override_get_db

    return TestClient(app)
