# Runbook: High API Latency Alert

## Alert Severity
- **Warning**: P95 > 1000ms
- **Critical**: P99 > 2000ms

## Impact
- Degraded user experience
- Potential timeout errors
- Service performance degradation

## Detection
Alert triggers when Prometheus detects sustained high latency:
```
histogram_quantile(0.95, memorytrust_api_latency) > 1000ms
histogram_quantile(0.99, memorytrust_api_latency) > 2000ms
```

## Immediate Actions (0-5 minutes)

### 1. Assess Current State
```bash
# Check current latency metrics in Grafana
# Navigate to: Performance Dashboard → API Latency Distribution

# Check active requests
docker exec memorytrust-memory-core curl -s http://localhost:8080/actuator/metrics/http.requests.total

# Check database connections
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c "SELECT count(*) FROM pg_stat_activity WHERE datname = 'memorytrust';"
```

### 2. Identify Bottleneck
```bash
# Check database latency
# In Grafana: Database Performance Dashboard → Query Latency Percentiles

# Check cache hit ratio
# In Grafana: Cache Efficiency Dashboard → Cache Hit Ratio

# Check Kafka consumer lag
# In Grafana: Kafka Metrics Dashboard → Consumer Lag

# Review application logs
docker logs --tail 100 memorytrust-memory-core | grep -E "WARN|ERROR"
```

### 3. Quick Fixes

#### If Database Latency is High
```bash
# Check long-running queries
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT pid, usename, query, query_start FROM pg_stat_activity WHERE state != 'idle' ORDER BY query_start;"

# Kill long-running queries (if safe)
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE query_start < now() - interval '10 minutes';"

# Analyze slow queries
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "EXPLAIN ANALYZE SELECT * FROM memory WHERE status = 'ACTIVE' LIMIT 1000;"
```

#### If Cache Hit Ratio is Low
```bash
# Check Redis connection
docker exec memorytrust-redis redis-cli ping

# Check Redis memory usage
docker exec memorytrust-redis redis-cli INFO memory

# Clear cache (if safe)
docker exec memorytrust-redis redis-cli FLUSHDB
```

#### If Kafka Lag is High
```bash
# Check Kafka consumer groups
docker exec memorytrust-kafka kafka-consumer-groups.sh \
  --bootstrap-server kafka:9092 --list

# Check consumer group lag
docker exec memorytrust-kafka kafka-consumer-groups.sh \
  --bootstrap-server kafka:9092 \
  --group memory-core-group \
  --describe
```

## Troubleshooting Steps (5-15 minutes)

### Database Performance
```bash
# 1. Check index usage
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT schemaname, tablename, indexname, idx_scan FROM pg_stat_user_indexes ORDER BY idx_scan ASC;"

# 2. Rebuild missing indexes
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "REINDEX DATABASE memorytrust;"

# 3. Vacuum and analyze
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "VACUUM ANALYZE;"

# 4. Check table size and bloat
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT schemaname, tablename, pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) FROM pg_tables WHERE schemaname NOT IN ('pg_catalog', 'information_schema') ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC;"
```

### Memory System
```bash
# 1. Check JVM memory
docker exec memorytrust-memory-core jcmd $(docker ps -q -f "name=memorytrust-memory-core") GC.heap_info

# 2. Check for memory leaks
docker exec memorytrust-memory-core jcmd $(docker ps -q -f "name=memorytrust-memory-core") Compiler.codecache

# 3. Enable GC logging
docker exec memorytrust-memory-core curl -X POST http://localhost:8080/actuator/jvm-heapdump
```

### Connection Pool
```bash
# 1. Check database connection pool status
curl http://localhost:8080/actuator/metrics/sql.connections.active

# 2. Check Redis connection pool
docker exec memorytrust-redis redis-cli CLIENT LIST

# 3. Monitor connection growth
watch -n 1 'docker exec memorytrust-memory-core curl -s http://localhost:8080/actuator/metrics/sql.connections.active'
```

## Mitigation Strategies (15-30 minutes)

### Scale Database
```bash
# 1. Increase database shared_buffers
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "ALTER SYSTEM SET shared_buffers = '256MB';"

# 2. Increase work_mem
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "ALTER SYSTEM SET work_mem = '64MB';"

# 3. Reload configuration
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT pg_reload_conf();"
```

### Scale Application
```bash
# 1. Increase connection pool
# Edit memory-core docker compose environment:
# SPRING_DATASOURCE_HIKARI_MAXIMUM-POOL-SIZE=20

# 2. Restart services
docker compose restart memory-core

# 3. Increase Kafka consumer threads (in application properties)
# spring.kafka.consumer.max-poll-records=500
# spring.kafka.consumer.fetch-max-bytes=10485760
```

### Add Read Replicas
```bash
# Edit compose.yaml to add postgres-read-replica service
# Configure memory-core to route read queries to replica
# Requires application code changes
```

## Validation

After implementing fixes, verify improvement:

```bash
# Monitor latency trend
# In Grafana: Performance Dashboard → API Latency Distribution
# Wait 5-10 minutes for data to stabilize

# Check alert status
curl http://localhost:9090/api/v1/query?query='ALERTS{alertname="HighAPILatency"}'

# Verify success in logs
docker logs --follow memorytrust-memory-core | grep "request.duration"
```

## Escalation

If latency remains high after 30 minutes:

1. **Page on-call engineer** (if SLA breach)
2. **Consider service degradation** - reduce features, enable read-only mode
3. **Failover to backup** (if infrastructure available)
4. **Post-incident review** - root cause analysis required

## Prevention

- **Monitor trends**: Set up alerts for latency increases > 50% over baseline
- **Capacity planning**: Reserve 30% headroom for peak loads
- **Regular optimization**: Weekly index analysis, query optimization
- **Load testing**: Monthly performance testing at 2x expected peak load
- **Gradual rollouts**: Only 10% of traffic for new code initially
