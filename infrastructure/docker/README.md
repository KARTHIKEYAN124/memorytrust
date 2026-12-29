# Docker Infrastructure for MemoryTrust

This directory contains Docker configurations for running MemoryTrust locally and in production environments.

## Quick Start

### Prerequisites

- Docker and Docker Compose 2.0+
- 8GB RAM minimum
- 50GB free disk space

### Local Development

```bash
# Start all services
docker-compose up -d

# Check service health
docker-compose ps

# View logs
docker-compose logs -f

# Stop all services
docker-compose down
```

### Services

The Docker Compose configuration includes:

- **PostgreSQL** (port 5432): Primary database with pgvector extension
- **Redis** (port 6379): Cache and session store
- **Zookeeper** (port 2181): Kafka coordination
- **Kafka** (port 9092): Event streaming
- **Ollama** (port 11434): Local LLM for embeddings
- **Memory Core** (port 8080): Spring Boot backend
- **AI Engine** (port 8000): FastAPI backend
- **Frontend** (port 3000): Next.js web application
- **Prometheus** (port 9090): Metrics collection
- **Grafana** (port 3001): Metrics visualization
- **Jaeger** (port 16686): Distributed tracing

## Environment Variables

Create a `.env` file in this directory:

```env
# Database
DB_PASSWORD=your_secure_password

# Redis
REDIS_PASSWORD=your_redis_password

# Grafana
GRAFANA_PASSWORD=your_grafana_password
```

## Health Checks

Each service includes health checks. Monitor status:

```bash
docker-compose ps
```

## Database Initialization

The PostgreSQL database is automatically initialized with:

- pgvector extension for similarity search
- Complete schema with indexes
- Sample views for analytics

Access the database:

```bash
docker-compose exec postgres psql -U memorytrust -d memorytrust
```

## Kafka Topics

Topics are auto-created on first use. Existing topics:

- `memory-candidates-received`
- `memory-created`
- `memory-verified`
- `memory-conflicts`
- `memory-quarantined`
- `memory-trust-updated`
- `memory-expired`
- `memory-repairs`
- `security-incidents`

## Volumes

Persistent volumes:

- `postgres_data`: PostgreSQL data
- `redis_data`: Redis data
- `zookeeper_data`: Zookeeper data
- `kafka_data`: Kafka data
- `ollama_data`: Ollama models
- `prometheus_data`: Prometheus metrics
- `grafana_data`: Grafana dashboards and configuration

## Monitoring

### Prometheus

Access at: http://localhost:9090

### Grafana

Access at: http://localhost:3001 (default: admin/admin)

### Jaeger

Access at: http://localhost:16686

## Production Deployment

### Multi-Stage Builds

Each Dockerfile uses multi-stage builds for optimization:

- Builder stage: Compiles application
- Runtime stage: Small, optimized image with only runtime dependencies

### Non-Root User

All containers run as non-root users:

- Python SDK: `appuser:1000`
- Spring Boot: `appuser:1000`
- Next.js: `appuser:1000`

### Resource Limits

Default resource limits in compose.yaml:

- Memory-core: 2GB limit, 1GB reservation
- AI-engine: 2GB limit, 1GB reservation
- Frontend: 512MB limit

Adjust based on your workload.

### Network Security

- All services use a private network: `memorytrust-network`
- No services expose unnecessary ports
- Database and cache behind security groups

## Troubleshooting

### Services won't start

```bash
# Check Docker daemon
docker version

# Check compose installation
docker-compose version

# View detailed logs
docker-compose logs service-name
```

### Database connection issues

```bash
# Test database connectivity
docker-compose exec memory-core curl -v http://postgres:5432

# Check database state
docker-compose exec postgres pg_isready -U memorytrust
```

### Memory/CPU issues

```bash
# Monitor resource usage
docker stats

# Increase limits in compose.yaml and restart
docker-compose restart memory-core
```

### Kafka consumer lag

```bash
docker-compose exec kafka kafka-consumer-groups.sh \
  --bootstrap-server kafka:9092 \
  --list
```

## Development Tips

### Rebuilding Images

```bash
# Rebuild all images
docker-compose build

# Rebuild specific service
docker-compose build memory-core

# No cache rebuild
docker-compose build --no-cache frontend
```

### Accessing Services

```bash
# Interactive bash in a container
docker-compose exec memory-core bash

# Run one-off command
docker-compose exec ai-engine python -c "import requests; print(requests.get('http://localhost:8000/health').json())"
```

### Viewing Logs

```bash
# All services
docker-compose logs -f

# Specific service
docker-compose logs -f memory-core

# Last 100 lines
docker-compose logs --tail=100 frontend

# Follow and filter
docker-compose logs -f | grep ERROR
```

## Production Considerations

For production deployment:

1. Use external database (AWS RDS, managed Postgres)
2. Use managed Redis (AWS ElastiCache, Redis Cloud)
3. Use managed Kafka (AWS MSK, Confluent Cloud)
4. Implement automated backups
5. Set up monitoring and alerting
6. Use secrets management (AWS Secrets Manager, HashiCorp Vault)
7. Implement load balancing and auto-scaling
8. Enable audit logging
9. Use private container registries
10. Implement network policies and WAF

See `../terraform/` for AWS infrastructure as code.

## Support

For issues or questions:

1. Check logs: `docker-compose logs service-name`
2. Verify health: `docker-compose ps`
3. Check resource usage: `docker stats`
4. Review configuration in compose.yaml
5. Consult individual service documentation

## Security

- All containers run as non-root users
- Sensitive data stored in volumes, not in images
- Use `.env` files for secrets (not in version control)
- Enable encryption for databases and caches
- Network isolation via Docker networks
- Regular security updates for base images

## Performance

- Database queries indexed for common patterns
- Redis caching for frequently accessed data
- Kafka for async event processing
- Multiple replicas for high availability
- Load balancing for horizontal scaling
- Connection pooling configured
- Monitoring and alerting enabled
