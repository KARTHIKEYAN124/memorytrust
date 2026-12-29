output "endpoint" {
  description = "RDS cluster endpoint"
  value       = aws_rds_cluster.main.endpoint
}

output "port" {
  description = "RDS cluster port"
  value       = aws_rds_cluster.main.port
}

output "instance_id" {
  description = "RDS instance ID"
  value       = aws_rds_cluster.main.id
}

output "arn" {
  description = "RDS cluster ARN"
  value       = aws_rds_cluster.main.arn
}

output "database_name" {
  description = "Database name"
  value       = aws_rds_cluster.main.database_name
}
