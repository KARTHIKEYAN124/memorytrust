# Runbook: Security Threat Detected Alert

## Alert Severity
- **Critical**: Threat detection triggered
- **Immediate action required**: Within 5 minutes

## Impact
- Potential data breach
- Unauthorized access attempt
- Memory poisoning attempt
- Service compromise

## Detection
Alert triggers when Prometheus detects:
```
rate(memorytrust_threats_detected_total[5m]) > 0
```

## Immediate Actions (0-5 minutes)

### 1. Confirm Alert and Gather Information
```bash
# Get threat details from logs
docker logs --tail 200 memorytrust-memory-core | grep -i "threat\|security\|attack"

# Check Security Events Dashboard in Grafana
# Navigate to: Security Events Dashboard → Threats Detected

# Get current threat count
curl http://localhost:9090/api/v1/query?query='increase(memorytrust_threats_detected_total[5m])'

# Check unauthorized access attempts
curl http://localhost:9090/api/v1/query?query='rate(memorytrust_unauthorized_access_total[5m])'
```

### 2. Identify Threat Type
```bash
# Check application logs for threat details
docker logs memorytrust-memory-core | grep -E "threat_type|severity|attack_pattern"

# Check audit logs
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT * FROM audit_logs WHERE created_at > NOW() - INTERVAL '5 minutes' ORDER BY created_at DESC LIMIT 20;"

# Check security events table
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT * FROM security_events WHERE created_at > NOW() - INTERVAL '5 minutes' ORDER BY created_at DESC LIMIT 20;"
```

### 3. Isolate Threat
```bash
# Identify affected user/session
docker logs memorytrust-memory-core | grep -E "user_id|session_id" | tail -10

# If SQL injection detected
# Check for unusual queries
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT query FROM pg_stat_statements WHERE query ILIKE '%UNION%' OR query ILIKE '%xp_%';"

# If unauthorized access
# Block specific IP (if available from logs)
# docker exec memorytrust-memory-core sudo iptables -A INPUT -s <IP> -j DROP

# Check active sessions
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT pid, usename, client_addr, state, query FROM pg_stat_activity WHERE datname = 'memorytrust';"
```

## Containment (5-10 minutes)

### SQL Injection Prevention
```bash
# 1. Enable query logging
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "ALTER SYSTEM SET log_statement = 'all'; SELECT pg_reload_conf();"

# 2. Kill suspicious sessions
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE query ILIKE '%UNION%';"

# 3. Check for data exfiltration
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT * FROM audit_logs WHERE operation = 'SELECT' AND created_at > NOW() - INTERVAL '10 minutes' ORDER BY created_at DESC LIMIT 50;"
```

### Unauthorized Access Prevention
```bash
# 1. Revoke suspicious credentials
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "ALTER USER <suspicious_user> WITH PASSWORD 'disabled'; REVOKE ALL ON DATABASE memorytrust FROM <suspicious_user>;"

# 2. Reset API tokens
# Check token issuance logs
docker logs memorytrust-memory-core | grep -i "token\|jwt" | tail -20

# 3. Enable API rate limiting
# Update application properties
# memorytrust.rate-limit.enabled=true
# memorytrust.rate-limit.requests-per-minute=100

docker compose restart memory-core
```

### Memory Poisoning Prevention
```bash
# 1. Identify compromised memories
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT id, content, created_at FROM memory WHERE created_at > NOW() - INTERVAL '10 minutes' AND status = 'ACTIVE';"

# 2. Mark suspicious memories as QUARANTINED
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "UPDATE memory SET status = 'QUARANTINED' WHERE id = <memory_id> AND created_at > NOW() - INTERVAL '10 minutes';"

# 3. Trigger memory repair process
curl -X POST http://localhost:8080/api/admin/memory/repair-all \
  -H "Authorization: Bearer <ADMIN_TOKEN>" \
  -H "Content-Type: application/json"
```

## Investigation (10-20 minutes)

### Gather Forensic Evidence
```bash
# 1. Export security logs
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "COPY security_events TO '/tmp/security_events.csv' WITH CSV HEADER;"

docker cp memorytrust-postgres:/tmp/security_events.csv ./security_events_$(date +%s).csv

# 2. Export audit logs
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "COPY audit_logs TO '/tmp/audit_logs.csv' WITH CSV HEADER;"

docker cp memorytrust-postgres:/tmp/audit_logs.csv ./audit_logs_$(date +%s).csv

# 3. Collect application logs
docker logs memorytrust-memory-core > memory_core_logs_$(date +%s).log
docker logs memorytrust-ai-engine > ai_engine_logs_$(date +%s).log

# 4. Collect system metrics
docker stats --no-stream > docker_stats_$(date +%s).txt
```

### Threat Analysis
```bash
# 1. Identify attack pattern
docker logs memorytrust-memory-core | grep -E "exception|error|malicious" | sort | uniq -c | sort -rn

# 2. Check request patterns
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT endpoint, COUNT(*) FROM audit_logs WHERE created_at > NOW() - INTERVAL '1 hour' GROUP BY endpoint ORDER BY COUNT DESC LIMIT 20;"

# 3. Identify compromised entities
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "SELECT user_id, COUNT(*) FROM audit_logs WHERE created_at > NOW() - INTERVAL '1 hour' AND operation = 'UNAUTHORIZED_ACCESS' GROUP BY user_id;"
```

## Remediation (20-30 minutes)

### Threat-Specific Actions

#### SQL Injection
```bash
# 1. Update prepared statements (code change required)
# 2. Enable statement caching
# 3. Implement query validation
# 4. Deploy hotfix

# Temporarily: Enable WAF rules
# docker compose -f compose.yaml -f nginx/waf.yaml up -d
```

#### Privilege Escalation
```bash
# 1. Reset all user passwords
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust << 'EOF'
UPDATE users SET password_hash = crypt('NEW_TEMP_PASSWORD', gen_salt('bf')) 
WHERE id IN (SELECT user_id FROM audit_logs WHERE operation = 'PRIVILEGE_ESCALATION' AND created_at > NOW() - INTERVAL '1 hour');
EOF

# 2. Force password reset on next login
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "UPDATE users SET force_password_change = true WHERE last_password_change < NOW() - INTERVAL '90 days';"

# 3. Revoke unnecessary permissions
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "REVOKE ALL PRIVILEGES ON memory FROM <user>; GRANT SELECT ON memory TO <user>;"
```

#### Memory Poisoning
```bash
# 1. Restore from backup
docker exec memorytrust-postgres pg_restore -d memorytrust /backups/memorytrust_backup_clean.sql

# 2. Or manually remove compromised memories
docker exec memorytrust-postgres psql -U memorytrust -d memorytrust -c \
  "DELETE FROM memory WHERE created_at > NOW() - INTERVAL '10 minutes' AND status = 'QUARANTINED';"

# 3. Run integrity check
curl -X POST http://localhost:8080/api/admin/memory/integrity-check \
  -H "Authorization: Bearer <ADMIN_TOKEN>"
```

## Validation & Recovery

```bash
# 1. Verify threat is contained
curl http://localhost:9090/api/v1/query?query='increase(memorytrust_threats_detected_total[5m])'

# 2. Check system health
curl http://localhost:8080/actuator/health

# 3. Run security tests
docker exec memorytrust-memory-core ./gradlew test -Dgroups=security

# 4. Monitor for 1 hour
# Watch: Security Events Dashboard for any new threats
```

## Communication

### Stakeholder Notification
- **Security Team**: Immediate notification
- **On-call Engineer**: Within 5 minutes
- **Engineering Manager**: Within 15 minutes
- **Customers** (if applicable): After containment confirmed
- **Legal/Compliance**: For breach assessment

## Post-Incident (Day 1-7)

### Root Cause Analysis
1. **Timeline reconstruction**: Document exact sequence of events
2. **Attack surface analysis**: How did attacker gain access?
3. **Preventability assessment**: Should we have caught this?
4. **Lessons learned**: Process improvements needed

### Prevention Measures
1. **Code security**: SAST scan, penetration testing
2. **Infrastructure**: WAF rules, network segmentation
3. **Process**: Code review requirements, security training
4. **Monitoring**: Enhanced alerting, anomaly detection

### Documentation
Create incident report with:
- Timeline of events
- Impact assessment
- Root cause
- Corrective actions
- Timeline for implementation
