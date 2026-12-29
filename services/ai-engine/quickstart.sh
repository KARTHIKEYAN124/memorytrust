#!/bin/bash

# MemoryTrust AI Engine Quick Start Script
# Automates setup and initialization

set -e

echo "================================"
echo "MemoryTrust AI Engine Quick Start"
echo "================================"
echo ""

# Color codes
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Functions
print_step() {
    echo -e "${GREEN}>>> $1${NC}"
}

print_error() {
    echo -e "${RED}✗ $1${NC}"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

# Check Python version
print_step "Checking Python version..."
PYTHON_VERSION=$(python3 --version 2>&1 | awk '{print $2}')
REQUIRED_VERSION="3.11"

if [[ "$PYTHON_VERSION" < "$REQUIRED_VERSION" ]]; then
    print_error "Python $REQUIRED_VERSION or higher required (found $PYTHON_VERSION)"
    exit 1
fi
print_success "Python $PYTHON_VERSION found"

# Create virtual environment
print_step "Creating virtual environment..."
if [ ! -d "venv" ]; then
    python3 -m venv venv
    print_success "Virtual environment created"
else
    print_success "Virtual environment already exists"
fi

# Activate virtual environment
print_step "Activating virtual environment..."
source venv/bin/activate
print_success "Virtual environment activated"

# Upgrade pip
print_step "Upgrading pip..."
pip install --upgrade pip setuptools wheel > /dev/null 2>&1
print_success "pip upgraded"

# Install dependencies
print_step "Installing dependencies..."
pip install -e . > /dev/null 2>&1
print_success "Dependencies installed"

# Check environment file
print_step "Checking environment configuration..."
if [ ! -f ".env" ]; then
    print_error ".env file not found"
    echo "Creating .env from .env.example..."
    cp .env.example .env
    echo ""
    echo -e "${YELLOW}! Please edit .env with your database credentials${NC}"
    echo "  nano .env"
    echo ""
fi
print_success "Environment file ready"

# Check database
print_step "Checking database connection..."
read -p "Database host (default: localhost): " DB_HOST
DB_HOST=${DB_HOST:-localhost}

read -p "Database port (default: 5432): " DB_PORT
DB_PORT=${DB_PORT:-5432}

read -p "Database user (default: postgres): " DB_USER
DB_USER=${DB_USER:-postgres}

read -p "Database password: " -s DB_PASSWORD
echo ""

# Update .env with values
sed -i "s/^DB_HOST=.*/DB_HOST=$DB_HOST/" .env
sed -i "s/^DB_PORT=.*/DB_PORT=$DB_PORT/" .env
sed -i "s/^DB_USER=.*/DB_USER=$DB_USER/" .env
sed -i "s/^DB_PASSWORD=.*/DB_PASSWORD=$DB_PASSWORD/" .env

# Test connection
if ! PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -c "SELECT 1" > /dev/null 2>&1; then
    print_error "Cannot connect to database"
    echo "Please verify:"
    echo "  - PostgreSQL is running"
    echo "  - Host: $DB_HOST"
    echo "  - Port: $DB_PORT"
    echo "  - User: $DB_USER"
    exit 1
fi
print_success "Database connection successful"

# Initialize database
print_step "Initializing database tables..."
python -c "from src.database import init_db; init_db()" 2>&1 || {
    print_error "Failed to initialize database"
    exit 1
}
print_success "Database tables created"

# Run tests
print_step "Running tests..."
read -p "Run tests? (y/n, default: y): " RUN_TESTS
RUN_TESTS=${RUN_TESTS:-y}

if [[ "$RUN_TESTS" == "y" ]]; then
    if pytest tests/ -v --tb=short > /dev/null 2>&1; then
        print_success "All tests passed"
    else
        echo -e "${YELLOW}Some tests failed - this may be okay if embedding service is not available${NC}"
        echo "Run 'pytest -v' for details"
    fi
fi

# Summary
echo ""
echo "================================"
echo "Setup Complete!"
echo "================================"
echo ""
echo -e "${GREEN}Next steps:${NC}"
echo ""
echo "1. Start the development server:"
echo "   ${YELLOW}make run${NC}"
echo "   or"
echo "   ${YELLOW}uvicorn src.main:app --reload${NC}"
echo ""
echo "2. Access the API:"
echo "   ${YELLOW}http://localhost:8000/api/v1/health${NC}"
echo ""
echo "3. API Documentation:"
echo "   ${YELLOW}http://localhost:8000/docs${NC}"
echo ""
echo "4. Run tests:"
echo "   ${YELLOW}pytest${NC}"
echo ""
echo "5. Deactivate virtual environment:"
echo "   ${YELLOW}deactivate${NC}"
echo ""
echo "For more information, see README.md and SETUP.md"
echo ""
