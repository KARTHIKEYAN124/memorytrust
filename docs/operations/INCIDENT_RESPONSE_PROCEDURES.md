# MemoryTrust Incident Response Procedures

## Overview
This document defines incident response procedures for MemoryTrust production systems. Incident severity is classified into 4 levels based on impact and urgency.

## Incident Severity Classification

### Severity 1 (Critical)
- **Impact**: Complete service outage or data loss
- **SLA**: Acknowledge within 5 minutes, begin remediation within 15 minutes
- **Escalation**: Page entire on-call team
- **Examples**: 
  - Database completely down
  - Security breach in progress
  - Data corruption or loss
  - All API endpoints returning 5xx errors

### Severity 2 (High)
- **Impact**: Major functionality degraded, significant performance issues
- **SLA**: Acknowledge within 15 minutes, begin remediation within 30 minutes
- **Escalation**: Page senior engineer + on-call
- **Examples**:
  - P95 latency > 2000ms sustained for 10+ minutes
  - 50%+ of requests returning errors
  - Memory repair success rate < 50%
  - Security event spike detected

### Severity 3 (Medium)
- **Impact**: Minor functionality affected, minor performance degradation
- **SLA**: Acknowledge within 30 minutes, begin remediation within 1 hour
- **Escalation**: Notify on-call engineer, can wait for business hours for non-critical items
- **Examples**:
  - P95 latency > 1000ms
  - Cache hit ratio < 50%
  - Kafka consumer lag > 1000 messages
  - Non-critical service down

### Severity 4 (Low)
- **Impact**: Minimal impact, informational alerts
- **SLA**: Acknowledge within 24 hours
- **Escalation**: Log ticket for triage
- **Examples**:
  - Slow query logs generated
  - Unused index warnings
  - Non-critical test failures

## Incident Response Workflow

### Phase 1: Detection (T+0)
1. **Alert triggered** in Prometheus/Grafana
2. **Automated systems** notify on-call engineer via:
   - PagerDuty alert
   - Slack notification
   - Email notification
3. **Alert contains**:
   - Incident description
   - Severity level
   - Affected service
   - Runbook link
   - Grafana dashboard link

### Phase 2: Acknowledgment (T+5-30 min)
1. **On-call engineer** acknowledges alert within SLA
2. **Join incident bridge** (Slack channel or Zoom)
3. **Assign incident commander**:
   - For Severity 1: Most senior available
   - For Severity 2-3: On-call engineer
   - For Severity 4: Can be assigned later
4. **Gather initial information**:
   - What is affected?
   - How many users/systems affected?
   - What was last change?
   - Current system state?

### Phase 3: Investigation (T+15 min - T+45 min)
1. **Incident commander** leads investigation
2. **Follow runbook** for specific alert type
3. **Document findings** in incident tracking:
   - Current metrics
   - Recent changes
   - Possible root causes
   - Initial impact assessment
4. **Quick wins**: Apply immediate fixes if safe and reversible

### Phase 4: Mitigation (T+30 min - T+2 hours)
1. **Decide on strategy**:
   - Hotfix and redeploy
   - Scale resources
   - Failover to backup
   - Degrade functionality
2. **Implement fix**:
   - Deploy changes
   - Monitor metrics
   - Validate success
3. **Keep stakeholders informed**:
   - Slack updates every 15 minutes
   - Customer communication if needed
   - Executive summary for severe incidents

### Phase 5: Resolution (T+2 hours - T+end)
1. **Confirm incident resolved**:
   - Metrics returned to normal
   - Alert cleared
   - User reports confirm
2. **Verify stability**:
   - Monitor for 30+ minutes
   - Check no cascading issues
3. **Update incident status**
4. **Begin post-incident analysis**

### Phase 6: Post-Incident (T+24 hours)
1. **Schedule incident review** (if Severity 1-2)
2. **Document root cause**
3. **Identify prevention measures**
4. **Create follow-up tasks**
5. **Publish summary** to team

## On-Call Escalation

### During Business Hours (9 AM - 6 PM)
1. **Primary on-call**: First line of response
2. **Secondary on-call**: Backup for escalation
3. **Service owner**: For architectural decisions
4. **CTO** (if Severity 1-2): Strategic decisions

### After Hours (6 PM - 9 AM)
1. **On-call engineer**: Primary responder
2. **Escalation manager**: Decides if critical enough to wake others
3. **If Severity 1**: Wake entire team, declare incident
4. **If Severity 2**: Wake on-call + manager
5. **If Severity 3-4**: On-call engineer handles, escalate if needed

## Communication Templates

### Slack - Initial Alert Acknowledgment
```
🚨 **INCIDENT ACKNOWLEDGED**
- **Incident**: [Alert Name]
- **Severity**: [1-4]
- **Service**: [Service Name]
- **Status**: Investigating
- **Runbook**: [Link]
- **Incident Commander**: @[Engineer]
- **ETA**: [Estimated resolution time]
```

### Slack - Investigation Update (every 15 min)
```
📊 **INVESTIGATION UPDATE** (T+30 min)
- **Current Status**: [Investigating | Mitigation | Recovery]
- **Finding**: [What we've learned]
- **Next Steps**: [What we're doing next]
- **Metrics**:
  - API Latency P95: [Value]
  - Error Rate: [Value]
  - Active Users Affected: [Value]
```

### Slack - Resolution
```
✅ **INCIDENT RESOLVED**
- **Incident**: [Alert Name]
- **Duration**: [Start time - End time]
- **Resolution**: [What fixed it]
- **Impact**: [X% of users affected for Y minutes]
- **Post-Incident Review**: [Date/Time]
```

### Customer Communication (if needed)
```
We identified and resolved a [X minute] outage affecting [service]. 
Root cause: [Brief explanation]
Impact: [X% of customers affected]
Prevention: [What we're doing to prevent recurrence]
Thank you for your patience.
```

## Common Incidents & Response

### Database Down
1. Check database health: `docker exec memorytrust-postgres pg_isready`
2. Check logs: `docker logs memorytrust-postgres`
3. Restart if hung: `docker restart memorytrust-postgres`
4. Check backups: `ls -la /backups/`
5. Restore from backup if corrupted
6. Run integrity check after restore

### High API Latency
See: `/docs/operations/runbooks/HIGH_API_LATENCY.md`

### Security Threat
See: `/docs/operations/runbooks/SECURITY_THREAT_DETECTED.md`

### High Memory Usage
1. Check OOM kills: `dmesg | tail -20`
2. Check Java heap: `docker exec memory-core jcmd 1 GC.heap_info`
3. Identify leaks: `docker exec memory-core jcmd 1 Compiler.codecache`
4. Force GC if safe: `docker exec memory-core jcmd 1 GC.run`
5. Restart JVM if needed: `docker restart memorytrust-memory-core`

### High Disk Usage
1. Check disk space: `df -h /`
2. Find large files: `du -sh /var/lib/docker/volumes/*/`
3. Check log files: `du -sh /var/log/`
4. Clear old logs: `find /var/log -name "*.log" -mtime +30 -delete`
5. Prune docker: `docker system prune -a`

### Kafka Consumer Lag High
1. Check consumer status: `docker exec kafka kafka-consumer-groups.sh --describe`
2. Add consumer threads: Increase `spring.kafka.consumer.concurrency`
3. Restart consumer: `docker restart memorytrust-ai-engine`
4. Check partition leadership: `docker exec kafka kafka-topics.sh --describe`

## Tools & Access

### Monitoring
- **Prometheus**: http://localhost:9090
- **Grafana**: http://localhost:3001 (admin/admin)
- **Jaeger**: http://localhost:16686
- **PagerDuty**: [Link]

### Services
- **API**: http://localhost:8080
- **AI Engine**: http://localhost:8000
- **Database**: localhost:5432
- **Redis**: localhost:6379
- **Kafka**: localhost:9092

### Commands
```bash
# View all services
docker compose ps

# View service logs
docker logs -f [service_name]

# Execute commands in container
docker exec [container_name] [command]

# Restart service
docker compose restart [service_name]

# Stop all services
docker compose down

# Start all services
docker compose up -d
```

## Prevention Measures

### Chaos Engineering
- Monthly chaos engineering exercises
- Simulate failures: database down, high latency, etc.
- Validate runbooks work as documented

### Synthetic Monitoring
- Continuous health checks every 60 seconds
- Alert on health check failures
- Early detection of issues

### Load Testing
- Monthly load testing at 2x peak expected load
- Identify bottlenecks before they're production issues
- Establish baseline metrics

### Code Review
- Mandatory peer review for all production code
- Security review for auth/cryptography changes
- Architecture review for schema changes

## Incident Metrics

Track these metrics monthly:
- **Mean Time to Acknowledge (MTAA)**: < 15 minutes
- **Mean Time to Resolve (MTTR)**: < 60 minutes (Severity 1)
- **Incidents per week**: < 1
- **Repeat incidents**: 0
- **Runbook accuracy**: > 90% first-time success

## Continuous Improvement

- **Weekly**: Review incident trends
- **Monthly**: Incident review meetings
- **Quarterly**: Update runbooks based on incidents
- **Yearly**: Incident response drill with full team
