# Memory Worker Quick Start

## 5-Minute Setup

### 1. Install Dependencies
```bash
cd services/memory-worker
pip install -e .
```

### 2. Configure Environment
```bash
cp .env.example .env
# Edit .env with your values
nano .env
```

### 3. Run Database Migrations
```bash
alembic upgrade head
```

### 4. Start Worker
```bash
python main.py
```

### 5. Verify Health
```bash
curl http://localhost:8001/health
```

## Quick Reference

### Key Endpoints
- **Health**: `GET http://localhost:8001/health`
- **Ready**: `GET http://localhost:8001/health/ready`

### Key Environment Variables
```env
DB_HOST=localhost              # PostgreSQL
REDIS_HOST=localhost           # Redis cache
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
LOG_LEVEL=INFO                 # DEBUG, INFO, WARNING, ERROR
```

### Common Commands
```bash
make help                       # Show all commands
make run                        # Start worker
make test                       # Run tests
make lint                       # Code quality
make docker-build              # Build image
```

### Docker Quick Start
```bash
docker build -t memorytrust-worker:latest .
docker run -d \
  --name memory-worker \
  --env-file .env \
  -p 8001:8001 \
  memorytrust-worker:latest
```

## Troubleshooting

### Worker won't start
1. Check database: `psql -h localhost -U postgres -d memorytrust`
2. Check Redis: `redis-cli ping`
3. Check Kafka: `kafka-broker-api-versions.sh --bootstrap-server localhost:9092`

### High memory usage
- Reduce `EMBEDDING_BATCH_SIZE` (default: 32)
- Reduce `KAFKA_MAX_POLL_RECORDS` (default: 100)

### Stuck jobs
```sql
SELECT * FROM worker_jobs WHERE status = 'PROCESSING' LIMIT 5;
UPDATE worker_jobs SET status = 'PENDING' WHERE job_id = 'xxx';
```

## Next Steps

1. **Development**: Read `README.md`
2. **Architecture**: Read `ARCHITECTURE.md`
3. **Full Details**: Read `IMPLEMENTATION_SUMMARY.md`

## Support

- Issues: Check logs with `tail -f logs.json`
- Database: Inspect `worker_jobs`, `worker_outbox` tables
- Kafka: Use consumer group tools
- API: See `src/event_handlers.py` for handler signatures
