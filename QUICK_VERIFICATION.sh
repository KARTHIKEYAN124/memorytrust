#!/bin/bash

# MemoryTrust Quick Verification Script
# Verifies that all major components are in place

set -e

echo "🔍 MemoryTrust Quick Verification"
echo "=================================="
echo ""

# Color codes
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

PASSED=0
FAILED=0

# Helper function
check_file() {
    if [ -f "$1" ]; then
        echo -e "${GREEN}✅${NC} $2"
        ((PASSED++))
    else
        echo -e "${RED}❌${NC} $2 (missing: $1)"
        ((FAILED++))
    fi
}

check_dir() {
    if [ -d "$1" ]; then
        echo -e "${GREEN}✅${NC} $2"
        ((PASSED++))
    else
        echo -e "${RED}❌${NC} $2 (missing: $1)"
        ((FAILED++))
    fi
}

echo "📁 Directory Structure"
echo "---------------------"
check_dir "apps/web" "Frontend (Next.js)"
check_dir "services/memory-core" "Backend (Spring Boot)"
check_dir "services/ai-engine" "Backend (FastAPI)"
check_dir "services/memory-worker" "Background Worker"
check_dir "packages/python-sdk" "Python SDK"
check_dir "packages/typescript-sdk" "TypeScript SDK"
check_dir "packages/mcp-server" "MCP Server"
check_dir "infrastructure/docker" "Docker Infrastructure"
check_dir "infrastructure/terraform" "Terraform IaC"
check_dir "research" "Research"
check_dir "tests" "Tests"
check_dir "docs" "Documentation"

echo ""
echo "📦 Core Configuration Files"
echo "----------------------------"
check_file "compose.yaml" "Docker Compose"
check_file ".env.example" "Environment template"
check_file "pom.xml" "Maven configuration"
check_file "apps/web/package.json" "Frontend packages"
check_file "services/ai-engine/pyproject.toml" "Python dependencies"
check_file "Makefile" "Development commands"

echo ""
echo "🗄️  Database"
echo "-------------"
check_file "services/memory-core/src/main/resources/db/migration/V1__initial_schema.sql" "Database schema (Flyway)"

echo ""
echo "🚀 Backend Services"
echo "-------------------"
check_file "services/memory-core/src/main/java/com/memorytrust/core/MemoryCoreApplication.java" "Spring Boot application"
check_file "services/memory-core/pom.xml" "Spring Boot Maven"
check_file "services/ai-engine/src/main.py" "FastAPI application"
check_file "services/ai-engine/pyproject.toml" "FastAPI dependencies"
check_file "services/memory-worker/main.py" "Worker application"

echo ""
echo "🌐 Frontend"
echo "------------"
check_file "apps/web/src/app/layout.tsx" "Layout component"
check_file "apps/web/src/app/dashboard/page.tsx" "Dashboard page"
check_file "apps/web/src/app/auth/login/page.tsx" "Login page"
check_file "apps/web/package.json" "Package configuration"

echo ""
echo "🔧 SDKs"
echo "-------"
check_file "packages/python-sdk/memorytrust/client.py" "Python SDK client"
check_file "packages/typescript-sdk/src/client.ts" "TypeScript SDK client"
check_file "packages/mcp-server/src/server.py" "MCP server"

echo ""
echo "🧪 Testing Infrastructure"
echo "------------------------"
check_file ".github/workflows/ci.yml" "CI workflow"
check_file ".github/workflows/security-scan.yml" "Security scan workflow"
check_file ".github/workflows/deploy-staging.yml" "Staging deployment"
check_file ".github/workflows/deploy-production.yml" "Production deployment"
check_file "tests/integration/MemoryIngestionIntegrationTest.java" "Integration tests"
check_file "tests/security/MemoryPoisoningTest.java" "Security tests"

echo ""
echo "📚 Documentation"
echo "----------------"
check_file "README.md" "Project README"
check_file "GETTING_STARTED.md" "Getting started guide"
check_file "CLAUDE.md" "Development guide"
check_file "SECURITY.md" "Security architecture"
check_file "FINAL_SUMMARY.md" "Final summary"

echo ""
echo "🌍 Infrastructure"
echo "-----------------"
check_file "infrastructure/docker/Dockerfile" "Docker containers"
check_file "infrastructure/terraform/main.tf" "Terraform modules"
check_file "scripts/deploy-staging.sh" "Staging deployment script"
check_file "scripts/deploy-production.sh" "Production deployment script"

echo ""
echo "====================================="
echo "✅ Passed: $PASSED"
echo "❌ Failed: $FAILED"
echo "====================================="
echo ""

if [ $FAILED -eq 0 ]; then
    echo -e "${GREEN}🎉 All checks passed! MemoryTrust is ready.${NC}"
    echo ""
    echo "Next steps:"
    echo "  1. docker compose up -d                    # Start services"
    echo "  2. make migrate-dev                        # Run migrations"
    echo "  3. make seed                               # Seed demo data"
    echo "  4. open http://localhost:3000              # View dashboard"
    echo ""
    exit 0
else
    echo -e "${RED}⚠️  Some checks failed. See above for details.${NC}"
    exit 1
fi
