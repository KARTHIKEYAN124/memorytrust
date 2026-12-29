#!/bin/bash

# MemoryTrust Staging Deployment Script
# Deploys to Railway or similar PaaS

set -e

echo "🚀 MemoryTrust Staging Deployment"
echo "=================================="

# Configuration
ENVIRONMENT="staging"
DOCKER_REGISTRY="${DOCKER_REGISTRY:-docker.io}"
DOCKER_ORG="${DOCKER_ORG:-memorytrust}"
RAILWAY_TOKEN="${RAILWAY_TOKEN:?Railway token not set}"
RAILWAY_PROJECT_ID="${RAILWAY_PROJECT_ID:?Railway project ID not set}"

# Build images
echo "📦 Building Docker images..."
docker compose build --no-cache

# Tag images
echo "🏷️  Tagging images..."
docker tag memorytrust-web:latest $DOCKER_REGISTRY/$DOCKER_ORG/web:staging
docker tag memorytrust-memory-core:latest $DOCKER_REGISTRY/$DOCKER_ORG/memory-core:staging
docker tag memorytrust-ai-engine:latest $DOCKER_REGISTRY/$DOCKER_ORG/ai-engine:staging
docker tag memorytrust-memory-worker:latest $DOCKER_REGISTRY/$DOCKER_ORG/memory-worker:staging

# Push images
echo "📤 Pushing to registry..."
docker push $DOCKER_REGISTRY/$DOCKER_ORG/web:staging
docker push $DOCKER_REGISTRY/$DOCKER_ORG/memory-core:staging
docker push $DOCKER_REGISTRY/$DOCKER_ORG/ai-engine:staging
docker push $DOCKER_REGISTRY/$DOCKER_ORG/memory-worker:staging

# Deploy using Railway CLI
echo "🚀 Deploying to Railway staging environment..."
railway up --environment $ENVIRONMENT

# Wait for deployment
echo "⏳ Waiting for deployment to stabilize..."
sleep 30

# Run smoke tests
echo "🧪 Running smoke tests..."
STAGING_URL="https://staging.memorytrust.dev"

# Test API health
if curl -f "${STAGING_URL}/api/v1/health" > /dev/null 2>&1; then
  echo "✅ API health check passed"
else
  echo "❌ API health check failed"
  exit 1
fi

# Test frontend
if curl -f "${STAGING_URL}/" > /dev/null 2>&1; then
  echo "✅ Frontend health check passed"
else
  echo "❌ Frontend health check failed"
  exit 1
fi

# Test database connectivity
if curl -f "${STAGING_URL}/api/v1/health/db" > /dev/null 2>&1; then
  echo "✅ Database connectivity check passed"
else
  echo "❌ Database connectivity check failed"
  exit 1
fi

echo ""
echo "✅ Staging deployment successful!"
echo ""
echo "Access at: https://staging.memorytrust.dev"
echo "API Docs: https://staging.memorytrust.dev/swagger-ui.html"
echo "Monitoring: https://staging-grafana.memorytrust.dev"
echo ""
echo "Next: Run integration tests and verify functionality"
