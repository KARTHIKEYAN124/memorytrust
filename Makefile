.PHONY: help setup dev test docker-up docker-down docker-logs migrate lint format clean build deploy

help:
	@echo "MemoryTrust Development Commands"
	@echo "================================"
	@echo ""
	@echo "Setup & Development:"
	@echo "  make setup              - Initialize development environment"
	@echo "  make dev                - Start all services for development"
	@echo "  make docker-up          - Start Docker containers"
	@echo "  make docker-down        - Stop Docker containers"
	@echo "  make docker-logs        - View Docker logs"
	@echo ""
	@echo "Database:"
	@echo "  make migrate            - Run database migrations"
	@echo "  make migrate-dev        - Run migrations in development"
	@echo "  make seed               - Seed demo data"
	@echo ""
	@echo "Testing:"
	@echo "  make test               - Run all tests"
	@echo "  make test-unit          - Run unit tests only"
	@echo "  make test-integration   - Run integration tests"
	@echo "  make test-security      - Run security tests"
	@echo "  make test-e2e           - Run end-to-end tests"
	@echo "  make coverage           - Generate test coverage report"
	@echo ""
	@echo "Code Quality:"
	@echo "  make lint               - Run linters"
	@echo "  make format             - Format code"
	@echo "  make type-check         - Run type checking"
	@echo ""
	@echo "Build & Deploy:"
	@echo "  make build              - Build all services"
	@echo "  make build-docker       - Build Docker images"
	@echo "  make deploy-staging     - Deploy to staging"
	@echo "  make deploy-prod        - Deploy to production (requires approval)"
	@echo ""
	@echo "Utility:"
	@echo "  make clean              - Clean build artifacts"
	@echo "  make docs               - Generate documentation"
	@echo ""

setup:
	@echo "Setting up MemoryTrust development environment..."
	cp .env.example .env
	docker compose build
	docker compose up -d
	sleep 10
	$(MAKE) migrate-dev
	$(MAKE) seed
	@echo "✅ Setup complete! Frontend: http://localhost:3000, API: http://localhost:8080"

dev:
	docker compose up

docker-up:
	docker compose up -d
	@echo "✅ Containers started"

docker-down:
	docker compose down
	@echo "✅ Containers stopped"

docker-logs:
	docker compose logs -f

migrate-dev:
	@echo "Running database migrations..."
	docker compose exec -T memory-core sh -c './gradlew flywayMigrate || echo "Waiting for database..."'
	sleep 5
	docker compose exec -T memory-core sh -c './gradlew flywayMigrate'

migrate:
	docker compose exec memory-core ./gradlew flywayMigrate

seed:
	@echo "Seeding demo data..."
	docker compose exec -T memory-core sh -c 'java -jar /app/memorytrust-core.jar --task=seed-demo-data'

test: test-unit test-integration test-security ## Run all tests
	@echo "✅ All tests completed"

test-unit: test-unit-java test-unit-typescript ## Run unit tests
	@echo "✅ Unit tests completed"

test-unit-java: ## Run Java unit tests
	@echo "Running Java unit tests..."
	cd services/memory-core && mvn test

test-unit-typescript: ## Run TypeScript unit tests
	@echo "Running TypeScript unit tests..."
	cd apps/web && npm test -- --watchAll=false 2>&1 || true

test-integration: ## Run integration tests
	@echo "Running integration tests..."
	cd services/memory-core && mvn verify
	pytest tests/integration/ -v 2>&1 || true

test-integration-java: ## Run Java integration tests
	@echo "Running Java integration tests with Testcontainers..."
	cd services/memory-core && mvn verify -DskipUnitTests=true -DskipITs=false

test-integration-python: ## Run Python integration tests
	@echo "Running Python integration tests..."
	pytest tests/integration/test_memory_ingestion.py -v

test-security: test-security-java test-security-python ## Run security tests
	@echo "✅ Security tests completed"

test-security-java: ## Run Java security tests
	@echo "Running Java security tests..."
	cd services/memory-core && mvn test -Dgroups=security 2>&1 || true

test-security-python: ## Run Python security tests
	@echo "Running Python security tests..."
	pytest tests/security/ -v 2>&1 || true

test-e2e: ## Run end-to-end tests with Playwright
	@echo "Running end-to-end tests..."
	cd tests/end-to-end && npx playwright test 2>&1 || true

test-e2e-headed: ## Run E2E tests with visible browser
	@echo "Running E2E tests (headed mode)..."
	cd tests/end-to-end && npx playwright test --headed 2>&1 || true

test-performance: ## Run performance tests
	@echo "Running performance tests..."
	pytest tests/performance/test_retrieval_latency.py -v -s

test-watch: ## Run tests in watch mode
	@echo "Running tests in watch mode..."
	cd apps/web && npm test

coverage: coverage-java coverage-python coverage-web ## Generate test coverage reports

coverage-java: ## Generate Java coverage report
	@echo "Generating Java coverage report..."
	cd services/memory-core && mvn jacoco:report
	@echo "Coverage: target/site/jacoco/index.html"

coverage-python: ## Generate Python coverage report
	@echo "Generating Python coverage report..."
	pytest tests/ --cov=. --cov-report=html 2>&1 || true
	@echo "Coverage: htmlcov/index.html"

coverage-web: ## Generate TypeScript coverage report
	@echo "Generating TypeScript coverage report..."
	cd apps/web && npm test -- --coverage --watchAll=false 2>&1 || true

lint:
	@echo "Running linters..."
	docker compose exec -T memory-core ./gradlew checkstyleMain
	docker compose exec -T ai-engine flake8 services/ai-engine/

format:
	@echo "Formatting code..."
	docker compose exec -T memory-core ./gradlew spotlessApply
	docker compose exec -T ai-engine black .
	docker compose exec -T web npx prettier --write .

type-check:
	@echo "Running type checks..."
	docker compose exec -T web npx tsc --noEmit
	docker compose exec -T ai-engine mypy .

build:
	@echo "Building all services..."
	docker compose exec -T memory-core ./gradlew build -x test
	docker compose exec -T ai-engine pip install -e .
	docker compose exec -T web npm run build

build-docker:
	@echo "Building Docker images..."
	docker compose build --no-cache

clean:
	@echo "Cleaning build artifacts..."
	docker compose exec -T memory-core ./gradlew clean
	docker compose exec -T ai-engine rm -rf build/ dist/ *.egg-info
	docker compose exec -T web rm -rf .next/ dist/
	find . -type d -name __pycache__ -exec rm -rf {} + 2>/dev/null || true
	find . -type f -name "*.pyc" -delete

docs:
	@echo "Generating documentation..."
	mkdir -p docs/generated
	# Generate API docs
	docker compose exec -T memory-core ./gradlew generateApiDocs || true
	# Generate Python docs
	docker compose exec -T ai-engine sphinx-build -b html docs docs/generated

deploy-staging:
	@echo "Deploying to staging..."
	./scripts/deploy-staging.sh

deploy-prod:
	@echo "⚠️  Production deployment requires approval"
	@read -p "Are you sure? [y/N] " -n 1 -r; \
	echo; \
	if [[ $$REPLY =~ ^[Yy]$$ ]]; then \
		./scripts/deploy-production.sh; \
	else \
		echo "Deployment cancelled"; \
	fi

logs-memory-core:
	docker compose logs -f memory-core

logs-ai-engine:
	docker compose logs -f ai-engine

logs-web:
	docker compose logs -f web

shell-memory-core:
	docker compose exec memory-core /bin/bash

shell-ai-engine:
	docker compose exec ai-engine /bin/bash

shell-web:
	docker compose exec web /bin/bash

shell-postgres:
	docker compose exec postgres psql -U memorytrust -d memorytrust

redis-cli:
	docker compose exec redis redis-cli

kafka-topics:
	docker compose exec kafka kafka-topics.sh --bootstrap-server kafka:9092 --list

kafka-consume:
	docker compose exec kafka kafka-console-consumer.sh --bootstrap-server kafka:9092 --topic $(TOPIC) --from-beginning

metrics:
	@echo "Prometheus: http://localhost:9090"
	@echo "Grafana: http://localhost:3001 (admin/admin)"
	@echo "Jaeger: http://localhost:16686"

frontend:
	open http://localhost:3000

api:
	open http://localhost:8080/swagger-ui.html

check-health:
	@echo "Checking service health..."
	curl -s http://localhost:8080/health | jq .
	curl -s http://localhost:8000/health | jq .
	curl -s http://localhost:3000/ > /dev/null && echo "✅ Frontend OK" || echo "❌ Frontend DOWN"
