output "api_url" {
  description = "Base URL of the employee API."
  value       = "${var.certificate_arn != null ? "https" : "http"}://${module.alb.dns_name}"
}

output "inbound_bucket" {
  description = "Upload HR extracts to s3://<bucket>/inbound/<file>.csv to trigger an import."
  value       = module.file_ingest.bucket_name
}

output "import_queue_url" {
  description = "Queue that receives the upload notifications."
  value       = module.file_ingest.queue_url
}

output "dashboard_name" {
  description = "CloudWatch dashboard for the environment."
  value       = module.observability.dashboard_name
}

output "alarm_topic_arn" {
  description = "SNS topic that receives alarms."
  value       = module.observability.alarm_topic_arn
}
