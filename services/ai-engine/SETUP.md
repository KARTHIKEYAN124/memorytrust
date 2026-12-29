# MemoryTrust AI Engine - Setup Guide

Complete setup instructions for development and production deployment.

## Table of Contents

1. [Prerequisites](#prerequisites)
2. [Local Development](#local-development)
3. [Docker Setup](#docker-setup)
4. [Production Deployment](#production-deployment)
5. [Database Migrations](#database-migrations)
6. [Configuration](#configuration)
7. [Troubleshooting](#troubleshooting)

## Prerequisites

### Required

- Python 3.11 or higher
- PostgreSQL 13 or higher
- Redis 6 or higher
- 4GB+ RAM
- 2GB+ free disk space

### Recommended

- NVIDIA GPU with CUDA support (for faster embeddings)
- Kafka 3+ (for async event processing)
- 8GB+ RAM
- SSD storage

### Installation by OS

#### macOS

```bash
# Install Homebrew if not already installed
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"

# Install dependencies
brew install python@3.11 postgresql redis

# Start services
brew services start postgresql
brew services start redis
```

#### Ubuntu/Debian

```bash
# Update package manager
sudo apt-get update

# Install dependencies
sudo apt-get install -y \
  python3.11 \
  python3.11-venv \
  python3.11-dev \
  postgresql \
  postgresql-contrib \
  redis-server \
  build-essential \
  libssl-dev \
  libffi-dev

# Start services
sudo systemctl start postgresql
sudo systemctl start redis-server
```

#### Windows

- Download and install [Python 3.11+](https://www.python.org/downloads/)
- Download and install [PostgreSQL](https://www.postgresql.org/download/windows/)
- Download and install [Redis](https://github.com/microsoftarchive/redis/releases) or use WSL2

## Local Development

### 1. Clone Repository

```bash
cd memorytrust/services/ai-engine
```

### 2. Create Virtual Environment

```bash
# Create venv
python3.11 -m venv venv

# Activate venv
# macOS/Linux:
source venv/bin/activate
# Windows:
venv\Scripts\activate
```

### 3. Install Dependencies

```bash
# Install requirements
pip install -e .

# Or for development with test tools
pip install -e ".[dev,test]"

# Install pre-commit hooks
pre-commit install
```

### 4. Configure Environment

```bash
# Copy example config
cp .env.example .env

# Edit .env with your settings
nano .env

# Key settings to review:
# - DB_HOST, DB_PORT, DB_USER, DB_PASSWORD
# - REDIS_HOST, REDIS_PORT
# - EMBEDDING_DEVICE (cpu or cuda)
```

### 5. Initialize Database

```bash
# Create database user and database
psql -U postgres -c "CREATE USER memorytrust WITH PASSWORD 'password';"
psql -U postgres -c "CREATE DATABASE memorytrust OWNER memorytrust;"

# Or use the helper script
python -m src.database
```

### 6. Run Development Server

```bash
# Start with auto-reload
make run

# Or manually:
uvicorn src.main:app --reload --host 0.0.0.0 --port 8000
```

### 7. Test Installation

```bash
# Health check
curl http://localhost:8000/api/v1/health

# Interactive docs
# Open: http://localhost:8000/docs
```

## Docker Setup

### Prerequisites

- Docker 20.10+
- Docker Compose 2.0+

### Single Service

```bash
# Build image
docker build -t memorytrust-ai-engine:latest .

# Run container
docker run -d \
  --name ai-engine \
  -p 8000:8000 \
  -e DB_HOST=host.docker.internal \
  -e REDIS_HOST=host.docker.internal \
  -v $(pwd)/logs:/app/logs \
  memorytrust-ai-engine:latest

# View logs
docker logs -f ai-engine

# Stop container
docker stop ai-engine
```

### Docker Compose

Create `docker-compose.yml`:

```yaml
version: '3.8'

services:
  postgres:
    image: postgres:15
    environment:
      POSTGRES_USER: memorytrust
      POSTGRES_PASSWORD: password
      POSTGRES_DB: memorytrust
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data

  redis:
    image: redis:7
    ports:
      - "6379:6379"
    volumes:
      - redis_data:/data

  kafka:
    image: confluentinc/cp-kafka:7.5.0
    environment:
      KAFKA_BROKER_ID: 1
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
    ports:
      - "9092:9092"
    depends_on:
      - zookeeper

  zookeeper:
    image: confluentinc/cp-zookeeper:7.5.0
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181
    ports:
      - "2181:2181"

  ai-engine:
    build: .
    ports:
      - "8000:8000"
    environment:
      DB_HOST: postgres
      REDIS_HOST: redis
      KAFKA_BOOTSTRAP_SERVERS: kafka:9092
      DEBUG: "true"
    depends_on:
      - postgres
      - redis
      - kafka
    volumes:
      - ./logs:/app/logs

volumes:
  postgres_data:
  redis_data:
```

```bash
# Start all services
docker-compose up -d

# View logs
docker-compose logs -f ai-engine

# Stop services
docker-compose down
```

## Production Deployment

### Pre-deployment Checklist

- [ ] Environment variables configured
- [ ] Database backups enabled
- [ ] Redis persistence configured
- [ ] Kafka replication configured
- [ ] SSL/TLS certificates obtained
- [ ] Logging aggregation setup
- [ ] Monitoring configured
- [ ] Load balancer configured

### Environment Configuration

Create `.env.production`:

```env
ENVIRONMENT=production
DEBUG=false
LOG_LEVEL=INFO

# Database (use managed service or HA setup)
DB_HOST=db.example.com
DB_PORT=5432
DB_USER=memorytrust
DB_PASSWORD=<secure-password>
DB_NAME=memorytrust
DB_POOL_SIZE=30
DB_MAX_OVERFLOW=20

# Redis (use managed service or cluster)
REDIS_HOST=redis.example.com
REDIS_PORT=6379
REDIS_PASSWORD=<secure-password>

# Kafka (use managed service)
KAFKA_BOOTSTRAP_SERVERS=kafka1:9092,kafka2:9092,kafka3:9092

# Embeddings (use GPU if available)
EMBEDDING_DEVICE=cuda

# LLM API Keys
LLM_API_KEY=sk-<your-key>
```

### Deployment Options

#### AWS ECS

```bash
# Build and push to ECR
aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin <account>.dkr.ecr.us-east-1.amazonaws.com
docker build -t memorytrust-ai-engine .
docker tag memorytrust-ai-engine:latest <account>.dkr.ecr.us-east-1.amazonaws.com/memorytrust-ai-engine:latest
docker push <account>.dkr.ecr.us-east-1.amazonaws.com/memorytrust-ai-engine:latest

# Update ECS task definition and service
aws ecs update-service --cluster memorytrust --service ai-engine --force-new-deployment
```

#### Kubernetes

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: ai-engine
spec:
  replicas: 3
  selector:
    matchLabels:
      app: ai-engine
  template:
    metadata:
      labels:
        app: ai-engine
    spec:
      containers:
      - name: ai-engine
        image: memorytrust-ai-engine:latest
        ports:
        - containerPort: 8000
        env:
        - name: DB_HOST
          valueFrom:
            secretKeyRef:
              name: ai-engine-secrets
              key: db-host
        # ... more env vars
        livenessProbe:
          httpGet:
            path: /api/v1/health
            port: 8000
          initialDelaySeconds: 30
          periodSeconds: 10
        resources:
          requests:
            memory: "2Gi"
            cpu: "500m"
          limits:
            memory: "4Gi"
            cpu: "2000m"
```

#### Heroku

```bash
# Create app
heroku create memorytrust-ai-engine

# Add PostgreSQL
heroku addons:create heroku-postgresql:standard-0

# Set environment variables
heroku config:set ENVIRONMENT=production DEBUG=false

# Deploy
git push heroku main
```

## Database Migrations

### Manual Migration

```bash
# Create migration
alembic revision --autogenerate -m "Add new field"

# Apply migrations
alembic upgrade head

# Rollback
alembic downgrade -1
```

### Backup Before Migration

```bash
# PostgreSQL backup
pg_dump -U memorytrust -h localhost memorytrust > backup_$(date +%Y%m%d_%H%M%S).sql

# Restore if needed
psql -U memorytrust -h localhost memorytrust < backup_<timestamp>.sql
```

## Configuration

### Database

```env
# Connection pooling
DB_POOL_SIZE=20          # Min connections in pool
DB_MAX_OVERFLOW=10       # Max additional connections

# Performance
DB_ECHO=false            # Log all SQL statements (dev only)
```

### Embeddings

```env
# Model selection
EMBEDDING_MODEL=sentence-transformers/all-MiniLM-L6-v2  # Small, fast
EMBEDDING_MODEL=sentence-transformers/all-mpnet-base-v2 # Larger, better

# Hardware
EMBEDDING_DEVICE=cpu     # CPU inference
EMBEDDING_DEVICE=cuda    # GPU inference (requires CUDA)

# Batch size
EMBEDDING_BATCH_SIZE=32  # Adjust based on memory
```

### Trust Scoring

```env
# Customize weights
TRUST_SCORE_WEIGHTS={
  "source_credibility": 0.3,
  "consistency": 0.3,
  "evidence_quality": 0.2,
  "temporal_recency": 0.1,
  "corroboration": 0.1
}
```

## Troubleshooting

### Cannot Connect to PostgreSQL

```bash
# Test connection
psql -U memorytrust -h localhost -d memorytrust

# Check if PostgreSQL is running
ps aux | grep postgres

# View PostgreSQL logs
tail -f /var/log/postgresql/postgresql.log  # macOS/Linux
```

### Embedding Model Download Issues

```bash
# Manual download
export HF_HOME=/cache
python -c "from sentence_transformers import SentenceTransformer; SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2')"

# Check disk space
df -h /cache
```

### Memory Issues During Embedding

```bash
# Reduce batch size
EMBEDDING_BATCH_SIZE=8

# Use smaller model
EMBEDDING_MODEL=sentence-transformers/all-MiniLM-L6-v2

# Monitor memory
while true; do ps aux | grep python; sleep 1; done
```

### Kafka Connection Issues

```bash
# Test Kafka connectivity
docker exec kafka kafka-broker-api-versions.sh --bootstrap-server localhost:9092

# Check consumer groups
docker exec kafka kafka-consumer-groups.sh --bootstrap-server kafka:9092 --list

# Reset consumer offset
docker exec kafka kafka-consumer-groups.sh --bootstrap-server kafka:9092 --group ai-engine --reset-offsets --to-earliest --execute
```

### Redis Connection Issues

```bash
# Test connection
redis-cli ping

# Monitor Redis
redis-cli MONITOR

# Check memory
redis-cli INFO memory
```

### High API Latency

1. Check database query performance:
   ```sql
   SELECT * FROM pg_stat_statements ORDER BY mean_exec_time DESC LIMIT 10;
   ```

2. Enable query logging:
   ```env
   DB_ECHO=true
   LOG_LEVEL=DEBUG
   ```

3. Check connection pool:
   ```python
   # In logs, look for "pool exhausted"
   # Increase DB_POOL_SIZE
   ```

4. Profile code:
   ```python
   import cProfile
   cProfile.run('function()')
   ```

## Health Checks

### Container Health

```bash
# Manual health check
curl http://localhost:8000/api/v1/health

# Docker health check
docker exec ai-engine curl -f http://localhost:8000/api/v1/health
```

### Database Health

```bash
# Test connection
python -c "from src.database import health_check; print(health_check())"
```

### Service Dependencies

```bash
# Check all dependencies
curl -s http://localhost:8000/api/v1/health | jq .dependencies
```

## Monitoring

### Application Metrics

Enable Prometheus metrics:

```env
ENABLE_METRICS=true
METRICS_PORT=9090
```

### Logging

Configure structured logging:

```env
LOG_LEVEL=INFO
LOG_FORMAT=json  # Production: json, Development: text
```

View logs:

```bash
# Local
tail -f logs/app.log

# Docker
docker logs -f ai-engine

# Docker Compose
docker-compose logs -f ai-engine
```

## Support

For issues or questions:

1. Check [README.md](README.md)
2. Review logs
3. Check [GitHub Issues](https://github.com/memorytrust/memorytrust/issues)
4. Contact team@memorytrust.dev
