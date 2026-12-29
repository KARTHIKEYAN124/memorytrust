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

test:
	@echo "Running all tests..."
	$(MAKE) test-unit
	$(MAKE) test-integration
	$(MAKE) test-security

test-unit:
	@echo "Running unit tests..."
	docker compose exec -T memory-core ./gradlew test
	docker compose exec -T ai-engine pytest -v tests/unit/

test-integration:
	@echo "Running integration tests..."
	docker compose exec -T memory-core ./gradlew integrationTest

test-security:
	@echo "Running security tests..."
	docker compose exec -T memory-core ./gradlew securityTest

test-e2e:
	@echo "Running end-to-end tests..."
	docker compose exec -T web npx playwright test

coverage:
	@echo "Generating coverage report..."
	docker compose exec -T memory-core ./gradlew jacocoTestReport
	docker compose exec -T ai-engine pytest --cov --cov-report=html
	@echo "Java coverage: target/site/jacoco/index.html"
	@echo "Python coverage: htmlcov/index.html"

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
