module "vpc" {
  source = "./modules/vpc"

  app_name   = var.app_name
  environment = var.environment
  cidr_block = var.vpc_cidr
}

module "security_groups" {
  source = "./modules/security-groups"

  app_name    = var.app_name
  environment = var.environment
  vpc_id      = module.vpc.vpc_id
}

module "rds" {
  source = "./modules/rds"

  app_name                = var.app_name
  environment             = var.environment
  db_name                 = var.db_name
  db_username             = var.db_username
  db_password             = var.db_password
  db_instance_class       = var.db_instance_class
  db_allocated_storage    = var.db_allocated_storage
  backup_retention_period = var.backup_retention_period
  backup_window           = "03:00-04:00"
  maintenance_window      = "mon:04:00-mon:05:00"

  subnet_ids              = module.vpc.database_subnets
  security_group_ids      = [module.security_groups.rds_sg_id]

  tags = var.tags
}

module "redis" {
  source = "./modules/redis"

  app_name       = var.app_name
  environment    = var.environment
  node_type      = var.redis_node_type
  num_cache_nodes = 2
  automatic_failover_enabled = true

  subnet_ids         = module.vpc.cache_subnets
  security_group_ids = [module.security_groups.redis_sg_id]

  tags = var.tags
}

module "msk" {
  source = "./modules/msk"

  app_name           = var.app_name
  environment        = var.environment
  broker_node_count  = 2
  broker_node_type   = "kafka.t3.small"
  kafka_version      = "3.6.0"
  storage_volume_size = 100

  subnet_ids         = module.vpc.private_subnets
  security_group_ids = [module.security_groups.kafka_sg_id]

  tags = var.tags
}

module "ecr" {
  source = "./modules/ecr"

  app_name    = var.app_name
  environment = var.environment

  repositories = {
    "memory-core" = {
      description = "Spring Boot memory core service"
    }
    "ai-engine" = {
      description = "FastAPI AI engine service"
    }
    "frontend" = {
      description = "Next.js frontend application"
    }
  }

  tags = var.tags
}

module "ecs" {
  source = "./modules/ecs"

  app_name    = var.app_name
  environment = var.environment

  vpc_id              = module.vpc.vpc_id
  subnet_ids          = module.vpc.private_subnets
  security_group_ids  = [module.security_groups.ecs_sg_id]

  rds_endpoint        = module.rds.endpoint
  rds_port            = module.rds.port
  redis_endpoint      = module.redis.endpoint
  kafka_brokers       = module.msk.broker_nodes

  memory_core_desired_count = var.memory_core_desired_count
  ai_engine_desired_count   = var.ai_engine_desired_count
  frontend_desired_count    = var.frontend_desired_count

  container_image_cpu    = var.container_image_cpu
  container_image_memory = var.container_image_memory

  ecr_repository_urls = {
    "memory-core" = module.ecr.repository_urls["memory-core"]
    "ai-engine"   = module.ecr.repository_urls["ai-engine"]
    "frontend"    = module.ecr.repository_urls["frontend"]
  }

  log_group_name = module.logs.log_group_name

  tags = var.tags

  depends_on = [
    module.rds,
    module.redis,
    module.msk,
  ]
}

module "alb" {
  source = "./modules/alb"

  app_name    = var.app_name
  environment = var.environment

  vpc_id             = module.vpc.vpc_id
  subnet_ids         = module.vpc.public_subnets
  security_group_ids = [module.security_groups.alb_sg_id]

  certificate_arn = var.certificate_arn
  domain_name     = var.domain_name

  memory_core_target_group_arn = module.ecs.memory_core_target_group_arn
  ai_engine_target_group_arn   = module.ecs.ai_engine_target_group_arn
  frontend_target_group_arn    = module.ecs.frontend_target_group_arn

  enable_waf = var.enable_waf

  tags = var.tags

  depends_on = [module.ecs]
}

module "auto_scaling" {
  source = "./modules/auto-scaling"

  environment = var.environment
  enabled     = var.enable_autoscaling

  memory_core_service_name = module.ecs.memory_core_service_name
  ai_engine_service_name   = module.ecs.ai_engine_service_name
  frontend_service_name    = module.ecs.frontend_service_name

  cluster_name = module.ecs.cluster_name

  min_capacity = var.min_capacity
  max_capacity = var.max_capacity

  tags = var.tags
}

module "monitoring" {
  source = "./modules/monitoring"

  app_name    = var.app_name
  environment = var.environment
  enabled     = var.enable_monitoring

  cluster_name = module.ecs.cluster_name
  alb_arn_suffix = module.alb.alb_arn_suffix

  rds_instance_id = module.rds.instance_id
  redis_cluster_id = module.redis.cluster_id

  alarm_email = var.environment == "prod" ? "ops@memorytrust.io" : null

  tags = var.tags
}

module "logs" {
  source = "./modules/logs"

  app_name            = var.app_name
  environment         = var.environment
  log_retention_days  = var.log_retention_days

  tags = var.tags
}

module "iam" {
  source = "./modules/iam"

  app_name    = var.app_name
  environment = var.environment

  ecs_task_execution_role_arn = module.ecs.task_execution_role_arn
  ecs_task_role_arn           = module.ecs.task_role_arn

  rds_resource_arn   = module.rds.arn
  redis_resource_arn = module.redis.arn
  s3_buckets = {
    logs = module.logs.s3_bucket_arn
  }

  tags = var.tags
}

module "backup" {
  source = "./modules/backup"

  app_name    = var.app_name
  environment = var.environment
  enabled     = var.enable_backup

  rds_instance_id = module.rds.instance_id

  tags = var.tags
}
