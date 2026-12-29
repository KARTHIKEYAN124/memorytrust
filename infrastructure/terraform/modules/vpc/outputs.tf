output "vpc_id" {
  description = "VPC ID"
  value       = aws_vpc.main.id
}

output "public_subnets" {
  description = "Public subnet IDs"
  value       = aws_subnet.public[*].id
}

output "private_subnets" {
  description = "Private subnet IDs"
  value       = aws_subnet.private[*].id
}

output "database_subnets" {
  description = "Database subnet IDs"
  value       = aws_subnet.database[*].id
}

output "cache_subnets" {
  description = "Cache subnet IDs"
  value       = aws_subnet.cache[*].id
}

output "nat_gateway_ips" {
  description = "NAT Gateway IPs"
  value       = aws_eip.nat[*].public_ip
}
