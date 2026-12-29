# MemoryTrust Operational Runbooks

Procedures for deploying, maintaining, and recovering MemoryTrust systems.

---

## 1. Deployment Procedures

### 1.1 Pre-Deployment Checklist

```
□ Infrastructure readiness
  □ Kubernetes cluster healthy (kubectl get nodes)
  □ Persistent storage available (kubectl get pvc)
  □ Database accessible and responding
  □ Redis cluster healthy (redis-cli cluster info)
  □ Kafka brokers up (kafka-broker-api-versions.sh)

□ Code quality
  □ All tests passing (mvn clean verify)
  □ Code coverage > 80% (coverage report reviewed)
  □ Security scan passed (no critical vulnerabilities)
  □ Performance baseline acceptable (k6 load test)
  □ No breaking API changes (API compatibility check)

□ Configuration
  □ Environment variables set (all required vars)
  □ Secrets configured (API keys, certificates)
  □ Feature flags set appropriately (new features disabled)
  □ Database migrations reviewed (DDL reviewed)
  □ Monitoring dashboards ready (Grafana configured)

□ Documentation
  □ Release notes written
  □ API changes documented
  □ Deployment guide updated
  □ Rollback procedure verified
  □ Stakeholders notified
```

### 1.2 Blue-Green Deployment Procedure

**Objective:** Zero-downtime deployment with instant rollback capability

**Prerequisites:** Two identical cluster environments (blue and green)

**Procedure:**

```
1. PREPARATION (Green environment)
   a) Verify green environment is ready
      kubectl get nodes -n prod-green
      kubectl get pod -n prod-green
   
   b) Run database migrations on green (if needed)
      kubectl apply -f migrations/prod-green-migrations.yaml
      kubectl logs -f job/db-migration
   
   c) Build and push new container image
      docker build -t ghcr.io/memorytrust/core:v1.5.0 .
      docker push ghcr.io/memorytrust/core:v1.5.0

2. DEPLOYMENT (Green environment)
   a) Update green deployment with new image
      kubectl set image deployment/memory-core \
        memory-core=ghcr.io/memorytrust/core:v1.5.0 \
        -n prod-green
   
   b) Wait for rollout to complete
      kubectl rollout status deployment/memory-core -n prod-green
   
   c) Verify pods are healthy
      kubectl get pod -n prod-green -o wide
      (Wait 5+ minutes for startup)

3. HEALTH CHECKS (Green environment)
   a) Run smoke tests
      ./scripts/smoke-tests.sh prod-green
      Expected output: All tests passing
   
   b) Check error rates
      Query Prometheus: rate(http_requests_total{status=~"5.."}[5m])
      Expected: < 0.001 (< 0.1%)
   
   c) Verify latency
      Query Prometheus: histogram_quantile(0.99, http_request_duration_seconds)
      Expected: < 200ms
   
   d) Check database replication lag
      SELECT NOW() - pg_last_xact_replay_timestamp() as lag;
      Expected: < 5 seconds

4. TRAFFIC SWITCH (Blue → Green)
   a) Update load balancer to point to green
      kubectl patch service api-gateway \
        -p '{"spec":{"selector":{"env":"prod-green"}}}' \
        -n prod
   
   b) Monitor error rates (5 minutes)
      Continuously check error rates in Grafana
      Alert threshold: > 1%
   
   c) Monitor latency (5 minutes)
      Watch P99 latency in Grafana
      Alert threshold: > 300ms
   
   d) Check application logs
      kubectl logs -f deployment/memory-core -n prod-green

5. VALIDATION (5+ minutes)
   a) Confirm zero errors from new version
      SELECT COUNT(*) FROM audit_logs 
      WHERE timestamp > now() - interval '5 minutes'
      AND environment = 'green'
      AND status = 'ERROR'
      Expected: 0 or very low
   
   b) Verify no data corruption
      SELECT COUNT(*) FROM memories
      SELECT COUNT(*) FROM contradictions
      Compare to baseline
   
   c) Check user complaints (Slack, email)
      No new support tickets about API errors

6. CLEANUP (Blue environment)
   a) Scale down old blue deployment
      kubectl scale deployment/memory-core --replicas=0 -n prod-blue
   
   b) Archive logs and metrics
      Backup Prometheus data
      Export deployment logs
   
   c) Keep blue on standby for 24 hours
      In case of emergency rollback

7. ROLLBACK PROCEDURE (If problems detected)
   a) Identify issue within 5 minutes
      Check error rates, latency, error logs
   
   b) Switch traffic back to blue
      kubectl patch service api-gateway \
        -p '{"spec":{"selector":{"env":"prod-blue"}}}' \
        -n prod
   
   c) Verify blue is healthy
      Confirm error rates back to normal
      Check latency returned to baseline
   
   d) Document incident
      What went wrong
      Root cause analysis
      Prevention measures
```

### 1.3 Canary Deployment Procedure

**Use for:** High-risk deployments or new features

**Procedure:**

```
1. DEPLOY CANARY (5% traffic)
   a) Deploy new version to separate namespace
      kubectl apply -f deployment-canary.yaml -n prod-canary
   
   b) Set up Istio virtual service (if using service mesh)
      kubectl apply -f istio/vs-canary.yaml
      (Routes 5% of traffic to canary)
   
   c) Monitor canary metrics for 15 minutes
      Error rate threshold: 0.5% (alert at 0.3%)
      Latency threshold: p99 < 250ms (alert at 200ms)
      Success rate threshold: 99% (alert at 98%)

2. GRADUAL ROLLOUT
   - 5% traffic for 15 minutes
   - 25% traffic for 30 minutes
   - 50% traffic for 30 minutes
   - 100% traffic (full cutover)
   
   Each stage monitors metrics, proceeds only if healthy

3. AUTOMATIC ROLLBACK
   If error rate > 1% or latency p99 > 500ms:
   - Automatically route all traffic to stable version
   - Alert on-call engineer
   - Trigger incident response
```

### 1.4 Database Migrations

**Prerequisites:** Backup verified, migration tested on staging

```
1. PRE-MIGRATION
   a) Take full backup
      pg_dump -U memorytrust memorytrust > backup-$(date +%s).sql
      aws s3 cp backup-*.sql s3://memorytrust-backups/
   
   b) Verify backup integrity
      pg_restore --list backup-*.sql > /dev/null
   
   c) Schedule maintenance window
      Notify users 48 hours in advance
   
   d) Stop automated repair jobs
      kubectl scale statefulset/repair-worker --replicas=0

2. MIGRATION
   a) Flyway migration (auto-sequenced)
      Version format: V{version}__Description.sql
      Location: services/memory-core/db/migration/
   
   b) Run migration on primary
      Flyway automatically runs on startup
      Or: mvn flyway:migrate
   
   c) Verify on replica
      Confirm migration applied successfully
      Check for replication lag: SELECT NOW() - pg_last_xact_replay_timestamp()
      Expected: < 2 seconds
   
   d) Monitor application
      Watch for errors during migration period
      Alert threshold: Any errors after migration completes

3. POST-MIGRATION
   a) Verify data integrity
      SELECT COUNT(*) FROM memories; (count should match baseline)
      SELECT COUNT(*) FROM contradictions;
      ANALYZE; (refresh statistics)
   
   b) Check index performance
      SELECT * FROM pg_stat_user_indexes 
      WHERE idx_scan < 10 AND size > 1000000; (unused indexes)
   
   c) Resume automated jobs
      kubectl scale statefulset/repair-worker --replicas=3
   
   d) Update monitoring
      If new tables/indexes added, update monitoring queries
```

---

## 2. Upgrade Procedures

### 2.1 Upgrade Checklist

```
Version: X.Y.Z → X.Y.(Z+1)
Upgrade Type: [ ] Patch  [ ] Minor  [ ] Major

□ Read release notes
□ Back up all data
□ Test upgrade in staging
□ Update dependencies
□ Run security scan
□ Verify API compatibility
□ Update documentation
□ Notify users
□ Prepare rollback plan
```

### 2.2 Application Upgrade (Spring Boot)

```bash
# 1. Update pom.xml
mvn versions:update-parent
mvn versions:use-latest-versions -DincludeProperties=spring.version

# 2. Test locally
mvn clean test
mvn clean verify

# 3. Build new image
docker build -t ghcr.io/memorytrust/core:v2.0.0 .
docker push ghcr.io/memorytrust/core:v2.0.0

# 4. Update deployment
kubectl set image deployment/memory-core \
  memory-core=ghcr.io/memorytrust/core:v2.0.0 \
  -n prod

# 5. Monitor rollout
kubectl rollout status deployment/memory-core -n prod

# 6. Verify health
curl https://api.memorytrust.io/health
# Expected: {"status": "healthy"}
```

### 2.3 Dependency Upgrade

```bash
# Check for updates
mvn versions:display-dependency-updates

# Update specific dependency
mvn versions:use-latest-versions -Dincludes=com.mysql:mysql-connector-java

# Check for breaking changes
git diff pom.xml
Review changelog: https://github.com/[lib]/releases

# Run full test suite
mvn clean verify

# If tests pass, commit
git commit -am "chore: upgrade [dependency] to [version]"
```

---

## 3. Disaster Recovery

### 3.1 Database Failure Recovery

**RTO:** 15 minutes | **RPO:** 5 minutes

```
SCENARIO: PostgreSQL primary is down

1. DETECT FAILURE (< 2 minutes)
   - Application receives connection refused
   - Prometheus alert: pg_up = 0
   - On-call notified automatically

2. AUTOMATIC FAILOVER (< 1 minute, Patroni)
   a) Patroni detects primary down
   b) Runs health checks on replicas
   c) Promotes healthiest replica to primary
   d) Updates DNS to point to new primary
   
   Commands to verify:
   patronictl -c /etc/patroni/patroni.yml list
   
   Expected output: New primary marked as "Leader"

3. APPLICATION RECONNECTION (< 5 minutes)
   a) Spring Boot retry logic reconnects
   b) Connection pooling established
   c) Traffic restored
   
   Monitor:
   - hikari.connections.usage: Should show 10-50 connections
   - jdbc.connections.active: Should be stable
   - http_requests_total: Should show recovery

4. POST-RECOVERY
   a) Inspect old primary
      Check why it failed: Logs, disk space, memory
   
   b) Repair or rebuild old primary
      If hardware failure: Order replacement
      If software issue: Rebuild from backup
   
   c) Rejoin to cluster when ready
      pg_basebackup -h new-primary -D /var/lib/postgresql/data
      Restart PostgreSQL

5. VALIDATION
   - All data present and consistent
   - No data loss beyond RPO
   - Replication lag acceptable (< 5s)
```

### 3.2 Data Corruption Recovery

**Scenario:** Corrupted memory records detected

```
1. ISOLATE ISSUE (Immediately)
   a) Identify corrupted records
      SELECT * FROM memories WHERE status IS NULL;
      SELECT * FROM contradictions WHERE memory_id NOT IN (...);
   
   b) Assess impact scope
      COUNT(*) for affected records
      List affected tenant IDs
   
   c) Notify affected customers
      "We detected an issue affecting your memories. Working on recovery."

2. DETERMINE RECOVERY STRATEGY
   - If < 1000 records: Restore from backup + replay
   - If > 1000 records: Full restore to point-before-corruption
   - If > 1 hour old: Accept data loss, notify customers

3. EXECUTE RECOVERY
   
   OPTION A: Point-in-time restore
   a) Stop application write access
      kubectl scale deployment/memory-core --replicas=0
   
   b) Restore to clean point
      pg_restore backup-2024-01-15.sql --clean
   
   c) Replay transaction log to point-before-corruption
      pg_config --bindir: /usr/lib/postgresql/15/bin
      /usr/lib/postgresql/15/bin/pg_waldump ... 
   
   d) Restart application
      kubectl scale deployment/memory-core --replicas=3
   
   OPTION B: Manual correction
   a) Write repair queries
      UPDATE memories SET status = 'ACTIVE' WHERE status IS NULL;
   
   b) Test on replica first
      Apply to replica, verify results, then to primary
   
   c) Verify data integrity
      Run consistency checks

4. PREVENTION
   - Add constraints to prevent NULL status
   - Add triggers to validate foreign keys
   - Regular backup integrity tests
   - Automatic corruption detection monitoring
```

### 3.3 Multi-Region Failover

**Scenario:** Entire region (Frankfurt, AWS eu-central-1) goes down

```
1. DETECT FAILURE
   - All instances in region unreachable
   - Health checks fail
   - DNS resolution times out

2. ACTIVATE STANDBY REGION (Ireland, AWS eu-west-1)
   a) Activate DNS failover (manual or automatic)
      aws route53 change-resource-record-sets --change-batch file://failover.json
   
   b) Scale up standby region
      kubectl -n prod-ir scale deployment/memory-core --replicas=100
      kubectl -n prod-ir scale deployment/api-gateway --replicas=20
   
   c) Promote read replicas to primary
      Standby region has read replicas of Frankfurt
      Promote using Patroni:
      patronictl -c /etc/patroni/patroni.yml failover
   
   d) Update application configuration
      Point to new region databases

3. DATA RECOVERY
   - Standby region has near-real-time replicas
   - RPO: 5 minutes (minimal data loss)
   - RTO: 15 minutes (acceptable)

4. VERIFICATION
   - All services responding
   - No cross-region latency issues (< 100ms)
   - Data consistency verified
   - User traffic restored

5. RESTORE OPERATIONS
   - Repair Frankfurt region
   - Resync databases
   - Restore to primary when ready
   - Run full failover test quarterly
```

---

## 4. Performance Tuning

### 4.1 Query Optimization

```sql
-- BEFORE: Slow search query (500ms)
SELECT * FROM memories
WHERE content ILIKE '%user preferences%'
AND tenant_id = $1
AND status = 'ACTIVE'
ORDER BY created_at DESC;

-- ANALYSIS
EXPLAIN ANALYZE
SELECT * FROM memories
WHERE content ILIKE '%user preferences%'
AND tenant_id = $1
AND status = 'ACTIVE';

-- Issue: Full table scan on content ILIKE search
-- Solution: Use vector search instead

-- AFTER: Fast semantic search (50ms)
SELECT m.* FROM memories m
ORDER BY m.embeddings <-> $1  -- Vector similarity
WHERE m.tenant_id = $2
AND m.status = 'ACTIVE'
LIMIT 20;

-- Or use full-text search with index
CREATE INDEX idx_memories_content_fts ON memories 
USING gin(to_tsvector('english', content));

SELECT * FROM memories
WHERE to_tsvector('english', content) @@ 
      plainto_tsquery('english', 'user preferences')
AND tenant_id = $1
AND status = 'ACTIVE'
ORDER BY created_at DESC;
```

### 4.2 Index Optimization

```sql
-- Find missing indexes
SELECT schemaname, tablename, attname, n_distinct, correlation
FROM pg_stats
WHERE schemaname = 'public'
  AND n_distinct > 100
  AND correlation < 0.1
ORDER BY n_distinct DESC;

-- Find unused indexes
SELECT schemaname, tablename, indexname, idx_scan
FROM pg_stat_user_indexes
WHERE idx_scan = 0
ORDER BY pg_relation_size(indexrelid) DESC;
-- Drop unused indexes if confirmed safe

-- Find slow index (many blocks accessed)
SELECT schemaname, tablename, indexname, idx_blks_read + idx_blks_hit as blocks
FROM pg_statio_user_indexes
WHERE idx_blks_read + idx_blks_hit > 10000
ORDER BY idx_blks_read + idx_blks_hit DESC;

-- Reindex if fragmented
REINDEX INDEX CONCURRENTLY idx_memories_tenant_id;
```

### 4.3 Redis Optimization

```bash
# Monitor memory usage
redis-cli INFO memory

# Check fragmentation
redis-cli INFO memory | grep mem_fragmentation_ratio
# If > 1.5: Consider restarting or defragmenting

# Monitor key eviction
redis-cli INFO evicted_keys
# If > 0: Increase max memory or adjust TTLs

# Check slow operations
redis-cli CONFIG GET slowlog-log-slower-than
redis-cli SLOWLOG GET 10

# Analyze key space
redis-cli INFO keyspace

# Optimize expiration
redis-cli CONFIG GET maxmemory-policy
# If NOEVICT: Consider LRU or other policies
redis-cli CONFIG SET maxmemory-policy "allkeys-lru"
```

---

## 5. Security Hardening

### 5.1 Regular Security Audits

```
Monthly checklist:
□ Check for exposed secrets
  git log -p | grep -i "password\|api_key\|secret"
  
□ Review IAM permissions
  kubectl auth can-i create secrets --as=system:serviceaccount:default:memory-core
  
□ Verify TLS certificates (90-day rotation)
  openssl x509 -in cert.pem -noout -dates
  
□ Check for public S3 buckets
  aws s3api list-buckets
  aws s3api get-bucket-acl --bucket memorytrust-backups
  
□ Review database users and privileges
  SELECT * FROM pg_user;
  SELECT grantee, privilege_type FROM role_table_grants;
  
□ Update dependencies for known CVEs
  npm audit
  mvn dependency:check
```

### 5.2 Access Control Audit

```bash
# Audit who has admin access
kubectl get clusterrolebindings -A | grep admin

# Check service account permissions
kubectl get serviceaccounts -A
kubectl describe sa memory-core-service-account -n prod

# Review secrets
kubectl get secrets -n prod
(Should be encrypted at rest)

# Check RBAC policies
kubectl get roles -A
kubectl get rolebindings -A

# Test principle of least privilege
kubectl auth can-i list pods --as=system:serviceaccount:prod:memory-core
# Should return "no" for unexpected permissions
```

---

## 6. Maintenance Windows

### 6.1 Planned Maintenance Schedule

```
Every Sunday 02:00-06:00 UTC (Low traffic period)

Activities:
1. Database maintenance
   - ANALYZE (optimize query planner): 20 min
   - VACUUM ANALYZE: 30 min
   - Reindex large tables: 40 min

2. Backup verification
   - Restore test on staging: 30 min
   - Verify data integrity: 20 min
   - Archive backups to cold storage: 15 min

3. Security updates
   - Apply OS patches: 10 min
   - Update dependencies: 15 min
   - Security audit: 30 min

4. Infrastructure
   - Node updates (rolling): 1 hour
   - Storage expansion verification: 20 min
   - Monitoring system health check: 10 min

Expected downtime: 0 (fully redundant systems)
Maintenance window capacity: 25% reduction during maintenance
```

### 6.2 Maintenance Notifications

```
Announcement (48 hours before):
"Scheduled maintenance on [DATE] 02:00-06:00 UTC
- Database optimization
- Security updates
- System monitoring

Expected impact: Minimal to none (99.95% availability target)
Contact: support@memorytrust.io for questions"

During maintenance:
- Status page updated: https://status.memorytrust.io
- Real-time updates on Twitter: @memorytrust_io
- Slack channel: #maintenance-updates

After maintenance:
- Detailed report on what was done
- Any issues encountered
- Performance improvements
```

---

## 7. Emergency Contacts

```
On-Call Rotation:
- Week 1-2: Alice (alice@memorytrust.io, +1-555-0001)
- Week 3-4: Bob (bob@memorytrust.io, +1-555-0002)
- Backup: Charlie (charlie@memorytrust.io, +1-555-0003)

Escalation Path:
- Automated alert -> Page on-call engineer
- No response in 5 min -> Escalate to manager
- P1 incident -> Page entire team

External Escalation:
- Major outage (> 1 hour) -> Contact vendors
- Data loss -> Notify legal, customers
- Security breach -> Notify CISO, law enforcement
```

---

**For questions or clarifications, contact ops-team@memorytrust.io**
