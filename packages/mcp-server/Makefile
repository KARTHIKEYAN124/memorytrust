.PHONY: help install dev test lint format check build docker-build docker-run clean

# Default target
help:
	@echo "MemoryTrust MCP Server - Development Tasks"
	@echo ""
	@echo "Usage: make [target]"
	@echo ""
	@echo "Available targets:"
	@echo "  install          Install dependencies with Poetry"
	@echo "  dev              Install development dependencies"
	@echo "  run              Run the MCP server locally"
	@echo "  test             Run tests with pytest"
	@echo "  test-cov         Run tests with coverage report"
	@echo "  lint             Run linters (ruff, mypy)"
	@echo "  format           Format code with black and isort"
	@echo "  check            Check code quality (lint + type check)"
	@echo "  build            Build distribution package"
	@echo "  docker-build     Build Docker image"
	@echo "  docker-run       Run Docker container"
	@echo "  docker-compose   Start services with docker-compose"
	@echo "  clean            Clean up build artifacts and cache"
	@echo "  example          Run example client"
	@echo ""

# Installation targets
install:
	poetry install

dev:
	poetry install --with dev

# Run targets
run:
	poetry run python src/server.py

example:
	poetry run python example_client.py

# Test targets
test:
	poetry run pytest tests/ -v

test-cov:
	poetry run pytest tests/ -v --cov=src --cov-report=html --cov-report=term-missing

test-watch:
	poetry run pytest tests/ -v --looponfail

# Code quality targets
lint:
	poetry run ruff check src tests
	poetry run mypy src

format:
	poetry run black src tests example_client.py
	poetry run isort src tests example_client.py

check: lint
	@echo "Code quality check passed!"

# Build targets
build:
	poetry build

docker-build:
	docker build -t memorytrust-mcp-server:latest .
	@echo "Docker image built successfully"

docker-run: docker-build
	docker run -it \
		-e MEMORYTRUST_API_BASE_URL=http://host.docker.internal:8080 \
		-e MEMORYTRUST_API_KEY=demo-key \
		-e MEMORYTRUST_USER_ID=demo-user \
		-e MEMORYTRUST_AGENT_ID=agent-001 \
		memorytrust-mcp-server:latest

docker-compose:
	docker-compose up -d
	@echo "Services started. Check status with: docker-compose ps"

docker-compose-down:
	docker-compose down
	@echo "Services stopped"

docker-logs:
	docker-compose logs -f mcp-server

# Cleanup targets
clean:
	find . -type d -name __pycache__ -exec rm -rf {} +
	find . -type f -name "*.pyc" -delete
	find . -type d -name ".pytest_cache" -exec rm -rf {} +
	find . -type d -name ".mypy_cache" -exec rm -rf {} +
	find . -type d -name ".coverage" -exec rm -rf {} +
	find . -type d -name "htmlcov" -exec rm -rf {} +
	find . -type d -name "build" -exec rm -rf {} +
	find . -type d -name "dist" -exec rm -rf {} +
	find . -type d -name "*.egg-info" -exec rm -rf {} +
	@echo "Clean complete"

# Documentation
docs:
	@echo "See README.md for documentation"
	@echo "API specification: docs/api.md"
	@echo "Security model: docs/security.md"
	@echo "Development guide: docs/development.md"
