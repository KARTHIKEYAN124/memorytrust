.PHONY: help install dev test lint format clean docker-build docker-run

help:
	@echo "MemoryTrust AI Engine - Available Commands"
	@echo "==========================================="
	@echo ""
	@echo "Setup:"
	@echo "  make install          Install dependencies"
	@echo "  make dev              Install dev dependencies"
	@echo "  make init-db          Initialize database"
	@echo ""
	@echo "Development:"
	@echo "  make run              Run development server (auto-reload)"
	@echo "  make test             Run all tests"
	@echo "  make test-fast        Run tests (no coverage)"
	@echo "  make test-unit        Run unit tests only"
	@echo "  make coverage         Run tests with coverage report"
	@echo ""
	@echo "Code Quality:"
	@echo "  make lint             Run linter (ruff)"
	@echo "  make format           Format code (black, isort)"
	@echo "  make type-check       Run type checker (mypy)"
	@echo "  make quality          Run all quality checks"
	@echo ""
	@echo "Docker:"
	@echo "  make docker-build     Build Docker image"
	@echo "  make docker-run       Run Docker container"
	@echo ""
	@echo "Maintenance:"
	@echo "  make clean            Clean build artifacts"
	@echo "  make docs             Generate documentation"
	@echo ""

install:
	pip install --upgrade pip
	pip install -e .

dev:
	pip install -e ".[dev,test]"
	pre-commit install

init-db:
	python -c "from src.database import init_db; init_db()"

run:
	uvicorn src.main:app --reload --host 0.0.0.0 --port 8000

test:
	pytest -v --cov=src --cov-report=html --cov-report=term-missing

test-fast:
	pytest -v

test-unit:
	pytest tests/ -v -k "not integration"

coverage:
	pytest --cov=src --cov-report=html --cov-report=term-missing
	@echo "Coverage report generated in htmlcov/index.html"

lint:
	ruff check src tests research_helpers.py

format:
	black src tests research_helpers.py
	isort src tests research_helpers.py

type-check:
	mypy src

quality: lint type-check
	@echo "All quality checks passed!"

docker-build:
	docker build -t memorytrust-ai-engine:latest .

docker-run:
	docker run -p 8000:8000 \
		-e DB_HOST=postgres \
		-e REDIS_HOST=redis \
		-e KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
		memorytrust-ai-engine:latest

docker-compose-up:
	docker-compose up -d

docker-compose-down:
	docker-compose down

clean:
	find . -type f -name "*.pyc" -delete
	find . -type d -name "__pycache__" -delete
	find . -type d -name "*.egg-info" -delete
	rm -rf build/ dist/ .coverage htmlcov/
	rm -rf .pytest_cache .mypy_cache .ruff_cache

docs:
	@echo "Documentation available in README.md"
	@echo "API docs: http://localhost:8000/docs"
	@echo "ReDoc: http://localhost:8000/redoc"

freeze:
	pip freeze > frozen-requirements.txt

.PHONY: $(shell sed -n 's/^\.PHONY: //p' Makefile)
