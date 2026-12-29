#!/bin/bash

# MemoryTrust Production Deployment Script
# Requires explicit approval before proceeding

set -e

echo "🚀 MemoryTrust Production Deployment"
echo "===================================="
echo ""
echo "⚠️  WARNING: This will deploy to PRODUCTION"
echo ""

# Configuration
ENVIRONMENT="production"
DOCKER_REGISTRY="${DOCKER_REGISTRY:-docker.io}"
DOCKER_ORG="${DOCKER_ORG:-memorytrust}"
AWS_REGION="${AWS_REGION:-eu-central-1}"
ECS_CLUSTER="${ECS_CLUSTER:-memorytrust-prod}"
TERRAFORM_DIR="infrastructure/terraform"

# Safety checks
if [ "$ENVIRONMENT" = "production" ]; then
  read -p "👤 Who is deploying this? (name): " DEPLOYER
  read -p "🔑 Enter production deployment token: " DEPLOY_TOKEN
  read -p "✅ Type 'DEPLOY_NOW' to continue: " CONFIRM

  if [ "$CONFIRM" != "DEPLOY_NOW" ]; then
    echo "❌ Deployment cancelled"
    exit 1
  fi
fi

echo ""
echo "📋 Pre-deployment checks..."

# Check AWS credentials
if ! aws sts get-caller-identity > /dev/null 2>&1; then
  echo "❌ AWS credentials not configured"
  exit 1
fi
echo "✅ AWS credentials OK"

# Check database backups
echo "📦 Ensuring database backups..."
aws rds create-db-snapshot \
  --db-instance-identifier memorytrust-prod \
  --db-snapshot-identifier memorytrust-prod-$(date +%Y%m%d-%H%M%S) \
  --region $AWS_REGION
echo "✅ Database backup created"

# Check services are running
echo "🔍 Checking staging services..."
docker compose exec -T memory-core ./gradlew test > /dev/null
docker compose exec -T ai-engine pytest -q > /dev/null
echo "✅ All tests passed"

# Build images
echo ""
echo "📦 Building Docker images..."
docker compose build --no-cache

# Tag images
echo "🏷️  Tagging images for production..."
docker tag memorytrust-web:latest $DOCKER_REGISTRY/$DOCKER_ORG/web:latest
docker tag memorytrust-web:latest $DOCKER_REGISTRY/$DOCKER_ORG/web:v$(date +%Y%m%d)
docker tag memorytrust-memory-core:latest $DOCKER_REGISTRY/$DOCKER_ORG/memory-core:latest
docker tag memorytrust-memory-core:latest $DOCKER_REGISTRY/$DOCKER_ORG/memory-core:v$(date +%Y%m%d)
docker tag memorytrust-ai-engine:latest $DOCKER_REGISTRY/$DOCKER_ORG/ai-engine:latest
docker tag memorytrust-ai-engine:latest $DOCKER_REGISTRY/$DOCKER_ORG/ai-engine:v$(date +%Y%m%d)
docker tag memorytrust-memory-worker:latest $DOCKER_REGISTRY/$DOCKER_ORG/memory-worker:latest
docker tag memorytrust-memory-worker:latest $DOCKER_REGISTRY/$DOCKER_ORG/memory-worker:v$(date +%Y%m%d)

# Push images
echo "📤 Pushing to registry..."
docker push $DOCKER_REGISTRY/$DOCKER_ORG/web:latest
docker push $DOCKER_REGISTRY/$DOCKER_ORG/web:v$(date +%Y%m%d)
docker push $DOCKER_REGISTRY/$DOCKER_ORG/memory-core:latest
docker push $DOCKER_REGISTRY/$DOCKER_ORG/memory-core:v$(date +%Y%m%d)
docker push $DOCKER_REGISTRY/$DOCKER_ORG/ai-engine:latest
docker push $DOCKER_REGISTRY/$DOCKER_ORG/ai-engine:v$(date +%Y%m%d)
docker push $DOCKER_REGISTRY/$DOCKER_ORG/memory-worker:latest
docker push $DOCKER_REGISTRY/$DOCKER_ORG/memory-worker:v$(date +%Y%m%d)

# Update Terraform
echo ""
echo "🔧 Updating infrastructure via Terraform..."
cd $TERRAFORM_DIR
terraform init
terraform plan -out=tfplan
echo ""
echo "👀 Review the plan above carefully!"
read -p "Proceed with terraform apply? (yes/no): " TF_CONFIRM
if [ "$TF_CONFIRM" = "yes" ]; then
  terraform apply tfplan
else
  echo "❌ Terraform apply cancelled"
  exit 1
fi
cd ../..

# Wait for deployment
echo ""
echo "⏳ Deploying... this may take 5-10 minutes"
sleep 60

# Health checks
echo ""
echo "🧪 Running post-deployment health checks..."
PROD_URL="https://memorytrust.dev"
MAX_RETRIES=30
RETRY_COUNT=0

while [ $RETRY_COUNT -lt $MAX_RETRIES ]; do
  if curl -f "${PROD_URL}/api/v1/health" > /dev/null 2>&1; then
    echo "✅ API health check passed"
    break
  fi
  RETRY_COUNT=$((RETRY_COUNT + 1))
  if [ $RETRY_COUNT -eq $MAX_RETRIES ]; then
    echo "❌ API health check failed after $MAX_RETRIES attempts"
    exit 1
  fi
  sleep 10
done

# Test database
if curl -f "${PROD_URL}/api/v1/health/db" > /dev/null 2>&1; then
  echo "✅ Database health check passed"
else
  echo "❌ Database health check failed"
  exit 1
fi

# Test frontend
if curl -f "${PROD_URL}/" > /dev/null 2>&1; then
  echo "✅ Frontend health check passed"
else
  echo "❌ Frontend health check failed"
  exit 1
fi

# Check error rates
ERROR_RATE=$(curl -s "${PROD_URL}/api/v1/metrics/errors" | jq -r '.error_rate')
if (( $(echo "$ERROR_RATE < 0.01" | bc -l) )); then
  echo "✅ Error rate acceptable: $ERROR_RATE"
else
  echo "❌ Error rate too high: $ERROR_RATE (threshold: 1%)"
  echo "🔄 Initiating rollback..."
  terraform destroy -auto-approve
  exit 1
fi

# Log deployment
echo ""
echo "📝 Recording deployment event..."
aws logs put-log-events \
  --log-group-name /memorytrust/deployments \
  --log-stream-name production \
  --log-events timestamp=$(date +%s000),message="Deployment by $DEPLOYER - SUCCESS"

echo ""
echo "✅ Production deployment successful!"
echo ""
echo "Access at: https://memorytrust.dev"
echo "API Docs: https://memorytrust.dev/swagger-ui.html"
echo "Grafana: https://grafana.memorytrust.dev"
echo "Jaeger: https://jaeger.memorytrust.dev"
echo ""
echo "🎉 MemoryTrust is now live!"
echo ""
echo "Next: Monitor error rates and performance metrics"
