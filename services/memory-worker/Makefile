.PHONY: help install dev test lint format clean docker-build docker-run migrate

help:
	@echo "MemoryTrust Memory Worker - Available Commands"
	@echo ""
	@echo "Setup:"
	@echo "  make install          Install dependencies"
	@echo "  make dev              Install dev dependencies"
	@echo ""
	@echo "Running:"
	@echo "  make run              Start worker"
	@echo "  make docker-build     Build Docker image"
	@echo "  make docker-run       Run Docker container"
	@echo ""
	@echo "Development:"
	@echo "  make test             Run tests"
	@echo "  make coverage         Run tests with coverage"
	@echo "  make lint             Run linters (ruff, mypy, black)"
	@echo "  make format           Format code with black and isort"
	@echo "  make type-check       Run type checking"
	@echo ""
	@echo "Database:"
	@echo "  make migrate          Run database migrations"
	@echo "  make migrate-new      Create new migration"
	@echo "  make migrate-down     Rollback last migration"
	@echo ""
	@echo "Maintenance:"
	@echo "  make clean            Clean build artifacts"
	@echo "  make clean-cache      Clean Python cache"

install:
	pip install --upgrade pip setuptools wheel
	pip install -e .

dev:
	pip install --upgrade pip setuptools wheel
	pip install -e ".[dev]"

run:
	python main.py

test:
	pytest -v --tb=short

coverage:
	pytest --cov=src --cov-report=term-missing --cov-report=html
	@echo "Coverage report generated in htmlcov/index.html"

lint:
	@echo "Running ruff..."
	ruff check src/
	@echo "Running black check..."
	black --check src/
	@echo "Running mypy..."
	mypy src/

format:
	black src/
	isort src/

type-check:
	mypy src/ --strict

migrate:
	alembic upgrade head

migrate-new:
	@read -p "Enter migration name: " name; \
	alembic revision --autogenerate -m "$$name"

migrate-down:
	alembic downgrade -1

docker-build:
	docker build -t memorytrust-worker:latest .

docker-run:
	docker run -d \
		--name memory-worker \
		--env-file .env \
		-p 8001:8001 \
		memorytrust-worker:latest

docker-logs:
	docker logs -f memory-worker

docker-stop:
	docker stop memory-worker
	docker rm memory-worker

clean:
	find . -type d -name __pycache__ -exec rm -rf {} +
	find . -type f -name "*.pyc" -delete
	find . -type d -name .pytest_cache -exec rm -rf {} +
	find . -type d -name htmlcov -exec rm -rf {} +
	find . -type f -name ".coverage" -delete
	find . -type d -name build -exec rm -rf {} +
	find . -type d -name dist -exec rm -rf {} +
	find . -type d -name "*.egg-info" -exec rm -rf {} +

clean-cache: clean
	find . -type d -name .mypy_cache -exec rm -rf {} +
	find . -type d -name .ruff_cache -exec rm -rf {} +

.DEFAULT_GOAL := help
