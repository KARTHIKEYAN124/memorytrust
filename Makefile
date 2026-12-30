.PHONY: help dev docker-up docker-down docker-logs test test-unit test-python test-sdks lint format type-check build clean check-health

help:
	@echo "MemoryTrust development commands"
	@echo "  make dev           - Run Docker Compose in the foreground"
	@echo "  make docker-up     - Start services in the background"
	@echo "  make docker-down   - Stop services"
	@echo "  make test          - Run Java, Python, SDK, and web checks"
	@echo "  make test-unit     - Run Java and Python tests"
	@echo "  make test-python   - Run AI engine, worker, and MCP tests"
	@echo "  make test-sdks     - Run Python and TypeScript SDK tests"
	@echo "  make lint          - Run web lint and format checks"
	@echo "  make format        - Format web sources"
	@echo "  make type-check    - Type check web sources"
	@echo "  make build         - Build Java and web applications"
	@echo "  make clean         - Remove build artifacts"

dev:
	docker compose up --build

docker-up:
	docker compose up -d --build

docker-down:
	docker compose down

docker-logs:
	docker compose logs -f

migrate:
	@echo "Flyway runs automatically on Spring startup. Start memory-core with Docker Compose."
	docker compose up -d memory-core

seed:
	@echo "No seed data is installed. Register a workspace through the web UI."

test-unit:
	cd services/memory-core && mvn test
	cd services/ai-engine && .venv/Scripts/python.exe -m pytest -q
	cd services/memory-worker && ../ai-engine/.venv/Scripts/python.exe -m pytest -q
	cd packages/mcp-server && ../../services/ai-engine/.venv/Scripts/python.exe -m pytest -q

test-python:
	cd services/ai-engine && .venv/Scripts/python.exe -m pytest -q
	cd services/memory-worker && ../ai-engine/.venv/Scripts/python.exe -m pytest -q
	cd packages/mcp-server && ../../services/ai-engine/.venv/Scripts/python.exe -m pytest -q

test-sdks:
	cd packages/python-sdk && ../../services/ai-engine/.venv/Scripts/python.exe -m pytest -q
	cd packages/typescript-sdk && npm ci && npm run build && npm test -- --run

test-web:
	cd apps/web && npm ci && npm run format:check && npm run type-check && npm run lint && npm run build

test: test-unit test-sdks test-web

lint:
	cd apps/web && npm run lint && npm run format:check

format:
	cd apps/web && npm run format

type-check:
	cd apps/web && npm run type-check

build:
	cd services/memory-core && mvn package
	cd apps/web && npm run build
	cd packages/typescript-sdk && npm run build

clean:
	cd services/memory-core && mvn clean
	cd apps/web && if exist .next rmdir /s /q .next

check-health:
	curl -f http://localhost:8080/api/v1/health
	curl -f http://localhost:8000/api/v1/health
	curl -f http://localhost:3000/
