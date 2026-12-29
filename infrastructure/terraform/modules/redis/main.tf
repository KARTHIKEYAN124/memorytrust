resource "aws_elasticache_subnet_group" "main" {
  name       = "${var.app_name}-redis-subnet-group-${var.environment}"
  subnet_ids = var.subnet_ids

  tags = {
    Name = "${var.app_name}-redis-subnet-group"
  }
}

resource "aws_elasticache_replication_group" "main" {
  replication_group_id          = "${var.app_name}-redis-${var.environment}"
  description                   = "MemoryTrust Redis cluster"
  engine                        = "redis"
  engine_version                = "7.0"
  node_type                     = var.node_type
  num_cache_clusters            = var.num_cache_nodes
  port                          = 6379
  parameter_group_name          = aws_elasticache_parameter_group.main.name
  subnet_group_name             = aws_elasticache_subnet_group.main.name
  security_group_ids            = var.security_group_ids

  automatic_failover_enabled     = var.automatic_failover_enabled
  multi_az_enabled              = var.automatic_failover_enabled
  at_rest_encryption_enabled    = true
  transit_encryption_enabled    = true
  auth_token                    = random_password.redis_auth_token.result
  auth_token_update_strategy    = "ROTATE"

  automatic_minor_version_upgrade = true
  maintenance_window             = "sun:03:00-sun:04:00"
  notification_topic_arn         = var.sns_topic_arn != "" ? var.sns_topic_arn : null

  log_delivery_configuration {
    destination      = var.log_group_name
    destination_type = "cloudwatch-logs"
    log_format       = "json"
    log_type         = "slow-log"
    enabled          = true
  }

  tags = merge(
    var.tags,
    {
      Name = "${var.app_name}-redis"
    }
  )

  depends_on = [aws_elasticache_parameter_group.main]
}

resource "aws_elasticache_parameter_group" "main" {
  name   = "${var.app_name}-redis-params-${var.environment}"
  family = "redis7"

  parameter {
    name  = "maxmemory-policy"
    value = "allkeys-lru"
  }

  parameter {
    name  = "timeout"
    value = "300"
  }

  tags = {
    Name = "${var.app_name}-redis-params"
  }
}

resource "random_password" "redis_auth_token" {
  length  = 32
  special = true
}

resource "aws_secretsmanager_secret" "redis_auth_token" {
  name                    = "${var.app_name}/redis-auth-token-${var.environment}"
  description             = "Redis authentication token"
  recovery_window_in_days = 7

  tags = {
    Name = "${var.app_name}-redis-auth-token"
  }
}

resource "aws_secretsmanager_secret_version" "redis_auth_token" {
  secret_id      = aws_secretsmanager_secret.redis_auth_token.id
  secret_string  = random_password.redis_auth_token.result
}
