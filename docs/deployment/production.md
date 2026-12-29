# MemoryTrust Production Deployment Guide

## Deployment Architecture

```
┌────────────────────────────────────────────────────────────────┐
│ AWS Production Infrastructure                                  │
│                                                                │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Public Subnet (ALB, CDN)                               │  │
│  │  - Application Load Balancer (HTTPS)                   │  │
│  │  - CloudFront Distribution (CDN)                       │  │
│  └────────────────────────────────────────────────────────┘  │
│                              ↓                                │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Private Subnet (Compute)                               │  │
│  │  - ECS Fargate (memory-core, ai-engine, workers)       │  │
│  │  - Auto Scaling Group                                  │  │
│  │  - Service Mesh (optional: AWS App Mesh)               │  │
│  └────────────────────────────────────────────────────────┘  │
│                              ↓                                │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Private Subnet (Data)                                  │  │
│  │  - RDS PostgreSQL (Multi-AZ, 2 replicas)              │  │
│  │  - ElastiCache Redis (Multi-AZ)                        │  │
│  │  - MSK Kafka (Multi-AZ, 3 brokers)                     │  │
│  │  - RDS for Neo4j (optional)                            │  │
│  └────────────────────────────────────────────────────────┘  │
│                              ↓                                │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Storage & Backups                                      │  │
│  │  - S3 (backups, exports, embeddings cache)             │  │
│  │  - EBS Snapshots (database backups)                    │  │
│  │  - Glacier (long-term archive)                         │  │
│  └────────────────────────────────────────────────────────┘  │
│                              ↓                                │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Observability & Security                               │  │
│  │  - CloudWatch (logs, metrics, alarms)                  │  │
│  │  - X-Ray (distributed tracing)                         │  │
│  │  - VPC Flow Logs (network traffic)                     │  │
│  │  - Config (compliance monitoring)                      │  │
│  │  - GuardDuty (threat detection)                        │  │
│  └────────────────────────────────────────────────────────┘  │
│                                                                │
└────────────────────────────────────────────────────────────────┘
```

## Pre-Deployment Checklist

### Infrastructure
- [ ] AWS account created and configured
- [ ] VPC with public/private subnets created
- [ ] Security groups configured
- [ ] IAM roles created with least privilege
- [ ] KMS keys created for encryption
- [ ] CloudFormation/Terraform templates tested

### Application
- [ ] All tests passing (unit, integration, e2e)
- [ ] Security tests completed
- [ ] Performance tests show acceptable metrics
- [ ] Load testing shows auto-scaling works
- [ ] Database migrations tested on staging
- [ ] All secrets moved to Secrets Manager

### Database
- [ ] Schema verified and tested
- [ ] Indexes created and optimized
- [ ] Backup strategy configured
- [ ] Disaster recovery tested
- [ ] Connection pooling configured
- [ ] RLS policies enabled

### Security
- [ ] SSL certificates obtained and valid
- [ ] WAF rules configured
- [ ] DDoS protection enabled
- [ ] Security headers configured
- [ ] Rate limiting enabled
- [ ] Audit logging enabled
- [ ] Encryption keys secured

### Monitoring
- [ ] CloudWatch alarms configured
- [ ] Log aggregation working
- [ ] Alerting channels set up
- [ ] On-call rotation established
- [ ] Dashboards created
- [ ] Baselines established

## Deployment Steps

### 1. Infrastructure Setup

```bash
# Using Terraform
cd infrastructure/terraform
terraform init
terraform plan -var-file=prod.tfvars
terraform apply -var-file=prod.tfvars
```

**Key Resources**:
- VPC with 3 AZs
- RDS PostgreSQL (db.r6i.2xlarge, Multi-AZ)
- ElastiCache Redis (cache.r6g.xlarge, Multi-AZ)
- MSK Kafka (3 brokers, Multi-AZ)
- ECS Fargate cluster
- ALB with HTTPS listener
- CloudFront distribution
- S3 buckets for backups/data

### 2. Database Initialization

```bash
# Create RDS PostgreSQL instance
# Apply Flyway migrations
aws s3 cp services/memory-core/src/main/resources/db/migration/ s3://bucket/migrations/

# Trigger migration in ECS task
aws ecs run-task \
  --cluster memorytrust-prod \
  --task-definition memory-core-migrations \
  --launch-type FARGATE \
  --network-configuration "awsvpcConfiguration={subnets=[subnet-xxx],securityGroups=[sg-xxx]}"

# Verify migration completed
aws rds describe-db-instances --db-instance-identifier memorytrust-prod
```

### 3. Deploy Application Services

```bash
# Build container images
docker build -t memory-core:1.0.0 services/memory-core/
docker build -t ai-engine:1.0.0 services/ai-engine/
docker build -t memory-worker:1.0.0 services/memory-worker/
docker build -t web:1.0.0 apps/web/

# Push to ECR
aws ecr get-login-password | docker login --username AWS --password-stdin xxx.dkr.ecr.us-east-1.amazonaws.com
docker tag memory-core:1.0.0 xxx.dkr.ecr.us-east-1.amazonaws.com/memory-core:1.0.0
docker push xxx.dkr.ecr.us-east-1.amazonaws.com/memory-core:1.0.0
# Repeat for other services

# Update ECS task definitions
aws ecs update-service \
  --cluster memorytrust-prod \
  --service memory-core \
  --force-new-deployment

# Wait for deployment
aws ecs wait services-stable \
  --cluster memorytrust-prod \
  --services memory-core memory-worker web ai-engine
```

### 4. Health Checks

```bash
# Check all services healthy
aws ecs describe-services \
  --cluster memorytrust-prod \
  --services memory-core memory-worker web ai-engine \
  --query 'services[*].{name:serviceName,status:status,running:runningCount,desired:desiredCount}'

# Check ELB target health
aws elbv2 describe-target-health \
  --target-group-arn arn:aws:elasticloadbalancing:...

# Test API endpoint
curl https://api.memorytrust.dev/api/v1/health

# Check database connectivity
aws rds describe-db-instances --db-instance-identifier memorytrust-prod
```

### 5. Database Warm-up

```bash
# Generate test traffic (5 minutes)
# This warms up connection pools and caches

load_test_duration=300
ab -n 10000 -c 100 -t $load_test_duration https://api.memorytrust.dev/api/v1/memories
```

## Security Hardening

### Network Security

```bash
# Restrict security group ingress
aws ec2 authorize-security-group-ingress \
  --group-id sg-xxx \
  --protocol tcp \
  --port 443 \
  --cidr 0.0.0.0/0

# No direct database access from internet
# Only ECS tasks can access RDS (via private security group)

# Enable VPC Flow Logs
aws ec2 create-flow-logs \
  --resource-type VPC \
  --resource-ids vpc-xxx \
  --traffic-type ALL \
  --log-destination-type cloud-watch-logs
```

### Encryption Configuration

```bash
# Enable RDS encryption
aws rds create-db-instance \
  --storage-encrypted \
  --kms-key-id arn:aws:kms:...

# Enable ElastiCache encryption
aws elasticache create-cache-cluster \
  --transit-encryption-enabled \
  --at-rest-encryption-enabled

# Enable S3 bucket encryption
aws s3api put-bucket-encryption \
  --bucket bucket-name \
  --server-side-encryption-configuration '{
    "Rules": [{
      "ApplyServerSideEncryptionByDefault": {
        "SSEAlgorithm": "aws:kms"
      }
    }]
  }'
```

### Secrets Management

```bash
# Store secrets in Secrets Manager
aws secretsmanager create-secret \
  --name memorytrust/prod/db-password \
  --secret-string "$(openssl rand -base64 32)"

# Retrieve in ECS task
aws secretsmanager get-secret-value \
  --secret-id memorytrust/prod/db-password
```

### WAF Configuration

```bash
# Create Web ACL
aws wafv2 create-web-acl \
  --scope CLOUDFRONT \
  --default-action Block={} \
  --rules [{
    "Name": "AllowCloudFront",
    "Priority": 0,
    "Action": {"Allow": {}},
    "Statement": {
      "IPSetReferenceStatement": {
        "Arn": "arn:aws:wafv2:...:ipset/cloudfront"
      }
    }
  }]
```

## Monitoring & Observability

### CloudWatch Dashboards

```bash
# Create dashboard
aws cloudwatch put-dashboard \
  --dashboard-name MemoryTrust-Prod \
  --dashboard-body file://dashboards/prod.json
```

**Key Metrics**:
- API latency (p50, p95, p99)
- Error rate by endpoint
- Database query latency
- Kafka consumer lag
- Cache hit rate
- Memory usage per service
- CPU utilization

### Alarms

```bash
# API latency alarm
aws cloudwatch put-metric-alarm \
  --alarm-name api-latency-high \
  --alarm-description "Alert if API p99 latency > 2 seconds" \
  --metric-name APILatencyP99 \
  --threshold 2000 \
  --comparison-operator GreaterThanThreshold \
  --alarm-actions arn:aws:sns:...

# Error rate alarm
aws cloudwatch put-metric-alarm \
  --alarm-name error-rate-high \
  --metric-name ErrorRate \
  --threshold 1 \
  --comparison-operator GreaterThanThreshold \
  --statistic Sum

# Database connection pool alarm
aws cloudwatch put-metric-alarm \
  --alarm-name db-connections-exhausted \
  --metric-name DBConnections \
  --threshold 95 \
  --comparison-operator GreaterThanThreshold
```

### Log Aggregation

```bash
# CloudWatch Logs Group
aws logs create-log-group --log-group-name /ecs/memorytrust-prod

# Log retention
aws logs put-retention-policy \
  --log-group-name /ecs/memorytrust-prod \
  --retention-in-days 30

# Log insights query
aws logs start-query \
  --log-group-name /ecs/memorytrust-prod \
  --start-time 1735404600 \
  --end-time 1735491000 \
  --query-string 'fields @timestamp, @message | stats count() as error_count by @message | sort error_count desc'
```

## Backup & Disaster Recovery

### Automated Backups

```bash
# RDS automated backups (Daily, retained 30 days)
aws rds modify-db-instance \
  --db-instance-identifier memorytrust-prod \
  --backup-retention-period 30 \
  --preferred-backup-window "03:00-04:00"

# Manual snapshot before major changes
aws rds create-db-snapshot \
  --db-instance-identifier memorytrust-prod \
  --db-snapshot-identifier memorytrust-prod-backup-$(date +%Y%m%d)

# EBS snapshots for persistent data
aws ec2 create-snapshots \
  --source-resource-ids vol-xxx \
  --description "MemoryTrust production backup"
```

### Disaster Recovery Testing

```bash
# Monthly: Test restore from snapshot
aws rds restore-db-instance-from-db-snapshot \
  --db-instance-identifier memorytrust-prod-restore-test \
  --db-snapshot-identifier memorytrust-prod-backup-20261229

# Verify restore
psql -h restore-endpoint -U admin -d memorytrust -c "SELECT COUNT(*) FROM memories;"

# Delete restore instance
aws rds delete-db-instance \
  --db-instance-identifier memorytrust-prod-restore-test \
  --skip-final-snapshot
```

## Scaling Configuration

### Auto Scaling

```bash
# Target tracking for memory-core
aws autoscaling put-scaling-policy \
  --auto-scaling-group-name memory-core-asg \
  --policy-name cpu-target-tracking \
  --policy-type TargetTrackingScaling \
  --target-tracking-configuration file://target-tracking-config.json

# Content of target-tracking-config.json:
{
  "TargetValue": 70.0,
  "PredefinedMetricSpecification": {
    "PredefinedMetricType": "ASGAverageCPUUtilization"
  },
  "ScaleOutCooldown": 60,
  "ScaleInCooldown": 300
}

# Scale up: 70% CPU → add instance
# Scale down: <30% CPU → remove instance (after 5 min cooldown)
```

### Database Scaling

```bash
# Monitor read replica lag
aws rds describe-db-instances \
  --query 'DBInstances[?DBInstanceIdentifier==`memorytrust-read-replica`].{Status:DBInstanceStatus,ReplicaLag:ReplicationLagInMilliseconds}'

# If read replica lag > 1000ms, add more replicas
aws rds create-db-instance-read-replica \
  --db-instance-identifier memorytrust-prod-read-2 \
  --source-db-instance-identifier memorytrust-prod
```

## Performance Tuning

### Database Query Optimization

```sql
-- Enable auto_explain for slow queries
CREATE EXTENSION IF NOT EXISTS auto_explain;
SET auto_explain.log_min_duration = 1000;  -- Log queries > 1 second

-- Analyze slow queries
EXPLAIN ANALYZE SELECT * FROM memories WHERE status = 'ACTIVE' LIMIT 100;

-- Create missing indexes
CREATE INDEX ON memories (workspace_id, status, created_at DESC);
```

### Caching Strategy

```bash
# Monitor Redis hit rate
redis-cli INFO stats | grep hit_rate

# Increase memory if hit rate < 80%
aws elasticache modify-cache-cluster \
  --cache-cluster-id memorytrust-prod \
  --cache-node-type cache.r6g.xlarge
```

## Deployment Workflow

### Blue-Green Deployment

```bash
# 1. Keep existing "blue" environment running
# 2. Deploy to new "green" environment in parallel
# 3. Run smoke tests on green
# 4. Switch traffic from blue to green
# 5. Keep blue as quick rollback

aws elbv2 modify-rule \
  --rule-arn arn:aws:elasticloadbalancing:... \
  --conditions Field=host-header,Values=api-green.memorytrust.dev \
  --actions Type=forward,TargetGroupArn=arn:aws:elasticloadbalancing:.../targetgroup/green/xxx

# If issues, switch back to blue
aws elbv2 modify-rule \
  --rule-arn arn:aws:elasticloadbalancing:... \
  --actions Type=forward,TargetGroupArn=arn:aws:elasticloadbalancing:.../targetgroup/blue/xxx
```

### Canary Deployment

```bash
# Deploy to 5% of traffic
# Monitor error rate and latency
# If good after 10 min, increase to 25%
# If good after 30 min, increase to 50%
# If good after 1 hour, complete rollout

# Implemented via Flagger or manual ECS task weight adjustment
aws ecs update-service \
  --cluster memorytrust-prod \
  --service memory-core \
  --deployment-configuration maximumPercent=105,minimumHealthyPercent=95
```

## Incident Response

### Service Degradation

```bash
1. Check CloudWatch alarms
2. Identify affected service
3. Check recent deployments (rollback if applicable)
4. Investigate logs for errors
5. If database issue: check query performance
6. If cache issue: restart Redis
7. If scale issue: trigger manual scaling up
8. Post-incident review within 24 hours
```

### Data Corruption

```bash
1. Identify affected data
2. Quarantine affected memories
3. Restore from backup to staging
4. Verify restoration and repair
5. Plan data migration back to production
6. Execute with approval from legal/compliance
```

## Compliance & Auditing

### Audit Trail

```bash
# All API calls logged to CloudWatch
# All database changes tracked via audit_events table
# All infrastructure changes via CloudTrail
# All access via VPC Flow Logs

aws cloudtrail describe-trails
aws cloudtrail lookup-events --max-results 50
```

### Compliance Reporting

```bash
# Generate SOC 2 report
aws s3 cp s3://bucket/compliance-reports/soc2-report.pdf .

# Generate GDPR report
aws s3 cp s3://bucket/compliance-reports/gdpr-report.pdf .

# Generate security findings
aws securityhub get-compliance-summary
```

## Troubleshooting Production Issues

See [Production Troubleshooting Guide](../troubleshooting/) (additional doc)

## References

- [AWS ECS Best Practices](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/)
- [AWS RDS Best Practices](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/)
- [Terraform AWS Docs](https://registry.terraform.io/providers/hashicorp/aws/latest/docs)
- [AWS Security Best Practices](https://aws.amazon.com/security/best-practices/)
