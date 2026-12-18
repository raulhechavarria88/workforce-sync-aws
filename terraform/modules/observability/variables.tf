variable "name" {
  description = "Prefix for the dashboard, alarms and SNS topic."
  type        = string
}

variable "alarm_email" {
  description = "Email address subscribed to alarm notifications. Null to skip the subscription."
  type        = string
  default     = null
}

variable "cluster_name" {
  description = "ECS cluster name."
  type        = string
}

variable "service_names" {
  description = "ECS services to monitor, keyed by a static label."
  type        = map(string)
}

variable "alb_arn_suffix" {
  description = "ARN suffix of the application load balancer."
  type        = string
}

variable "target_group_arn_suffix" {
  description = "ARN suffix of the API target group."
  type        = string
}

variable "dlq_name" {
  description = "Dead-letter queue whose backlog signals failed imports."
  type        = string
}

variable "queue_name" {
  description = "Main notification queue."
  type        = string
}

variable "db_instance_identifier" {
  description = "RDS instance identifier."
  type        = string
}
