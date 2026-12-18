output "address" {
  description = "Hostname of the database instance."
  value       = aws_db_instance.this.address
}

output "port" {
  description = "Port of the database instance."
  value       = aws_db_instance.this.port
}

output "database_name" {
  description = "Name of the application database."
  value       = aws_db_instance.this.db_name
}

output "instance_identifier" {
  description = "RDS instance identifier, used as a CloudWatch metric dimension."
  value       = aws_db_instance.this.identifier
}

output "master_user_secret_arn" {
  description = "Secrets Manager secret holding the generated master credentials (JSON keys username and password)."
  value       = aws_db_instance.this.master_user_secret[0].secret_arn
}
