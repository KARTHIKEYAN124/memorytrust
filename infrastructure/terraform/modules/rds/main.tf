# RDS PostgreSQL with pgvector

resource "aws_db_subnet_group" "main" {
  name       = "${var.app_name}-db-subnet-group-${var.environment}"
  subnet_ids = var.subnet_ids

  tags = {
    Name = "${var.app_name}-db-subnet-group"
  }
}

resource "aws_rds_cluster_parameter_group" "main" {
  name        = "${var.app_name}-cluster-params-${var.environment}"
  family      = "aurora-postgresql16"
  description = "Cluster parameter group for MemoryTrust"

  parameter {
    name  = "shared_preload_libraries"
    value = "pgvector"
  }

  tags = {
    Name = "${var.app_name}-cluster-params"
  }
}

resource "aws_db_parameter_group" "main" {
  name        = "${var.app_name}-db-params-${var.environment}"
  family      = "postgres16"
  description = "Parameter group for MemoryTrust"

  parameter {
    name  = "shared_preload_libraries"
    value = "pgvector"
  }

  tags = {
    Name = "${var.app_name}-db-params"
  }
}

resource "aws_rds_cluster" "main" {
  cluster_identifier              = "${var.app_name}-cluster-${var.environment}"
  engine                          = "aurora-postgresql"
  engine_version                  = "16.1"
  database_name                   = var.db_name
  master_username                 = var.db_username
  master_password                 = var.db_password
  db_cluster_parameter_group_name = aws_db_cluster_parameter_group.main.name
  db_subnet_group_name            = aws_db_subnet_group.main.name
  vpc_security_group_ids          = var.security_group_ids

  backup_retention_period      = var.backup_retention_period
  preferred_backup_window      = var.backup_window
  preferred_maintenance_window = var.maintenance_window
  copy_tags_to_snapshot        = true
  skip_final_snapshot          = var.environment != "prod"
  final_snapshot_identifier    = var.environment != "prod" ? null : "${var.app_name}-final-snapshot-${formatdate("YYYY-MM-DD-hhmm", timestamp())}"

  enabled_cloudwatch_logs_exports = ["postgresql"]
  storage_encrypted               = true
  deletion_protection             = var.environment == "prod"

  tags = merge(
    var.tags,
    {
      Name = "${var.app_name}-db-cluster"
    }
  )
}

resource "aws_rds_cluster_instance" "main" {
  count              = 2
  identifier         = "${var.app_name}-instance-${count.index + 1}-${var.environment}"
  cluster_identifier = aws_rds_cluster.main.id
  instance_class     = var.db_instance_class
  engine              = aws_rds_cluster.main.engine
  engine_version      = aws_rds_cluster.main.engine_version

  db_parameter_group_name = aws_db_parameter_group.main.name
  performance_insights_enabled = true
  monitoring_interval     = 60
  monitoring_role_arn     = aws_iam_role.rds_monitoring.arn

  tags = merge(
    var.tags,
    {
      Name = "${var.app_name}-db-instance-${count.index + 1}"
    }
  )
}

resource "aws_iam_role" "rds_monitoring" {
  name = "${var.app_name}-rds-monitoring-role-${var.environment}"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Action = "sts:AssumeRole"
        Effect = "Allow"
        Principal = {
          Service = "monitoring.rds.amazonaws.com"
        }
      }
    ]
  })

  tags = {
    Name = "${var.app_name}-rds-monitoring-role"
  }
}

resource "aws_iam_role_policy_attachment" "rds_monitoring" {
  role       = aws_iam_role.rds_monitoring.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AmazonRDSEnhancedMonitoringRole"
}
