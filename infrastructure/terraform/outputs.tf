output "vpc_id" {
  description = "VPC ID"
  value       = module.vpc.vpc_id
}

output "rds_endpoint" {
  description = "RDS database endpoint"
  value       = module.rds.endpoint
  sensitive   = true
}

output "rds_port" {
  description = "RDS database port"
  value       = module.rds.port
}

output "redis_endpoint" {
  description = "ElastiCache Redis endpoint"
  value       = module.redis.endpoint
  sensitive   = true
}

output "redis_port" {
  description = "ElastiCache Redis port"
  value       = module.redis.port
}

output "kafka_brokers" {
  description = "MSK Kafka broker nodes"
  value       = module.msk.broker_nodes
  sensitive   = true
}

output "ecs_cluster_name" {
  description = "ECS cluster name"
  value       = module.ecs.cluster_name
}

output "ecs_cluster_arn" {
  description = "ECS cluster ARN"
  value       = module.ecs.cluster_arn
}

output "memory_core_service_name" {
  description = "Memory core ECS service name"
  value       = module.ecs.memory_core_service_name
}

output "ai_engine_service_name" {
  description = "AI engine ECS service name"
  value       = module.ecs.ai_engine_service_name
}

output "frontend_service_name" {
  description = "Frontend ECS service name"
  value       = module.ecs.frontend_service_name
}

output "alb_dns_name" {
  description = "ALB DNS name"
  value       = module.alb.alb_dns_name
}

output "alb_arn" {
  description = "ALB ARN"
  value       = module.alb.alb_arn
}

output "ecr_repository_urls" {
  description = "ECR repository URLs"
  value       = module.ecr.repository_urls
}

output "cloudwatch_log_group_name" {
  description = "CloudWatch log group name"
  value       = module.logs.log_group_name
}

output "cloudwatch_log_group_arn" {
  description = "CloudWatch log group ARN"
  value       = module.logs.log_group_arn
}

output "monitoring_dashboard_url" {
  description = "URL to CloudWatch monitoring dashboard"
  value       = "https://console.aws.amazon.com/cloudwatch/home?region=${var.aws_region}#dashboards:name=${module.monitoring.dashboard_name}"
}

output "connection_strings" {
  description = "Connection strings for services"
  value = {
    database = "postgresql://${var.db_username}@${module.rds.endpoint}:${module.rds.port}/${var.db_name}"
    redis    = "redis://${module.redis.endpoint}:${module.redis.port}"
    kafka    = "BOOTSTRAP_SERVERS=${join(",", module.msk.broker_nodes)}"
  }
  sensitive = true
}
