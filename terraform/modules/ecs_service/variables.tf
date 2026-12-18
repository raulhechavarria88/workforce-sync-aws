variable "name" {
  description = "Service name, also used as the container name and resource name prefix."
  type        = string
}

variable "cluster_arn" {
  description = "ECS cluster that runs the service."
  type        = string
}

variable "cluster_name" {
  description = "ECS cluster name, used for the autoscaling resource ID."
  type        = string
}

variable "vpc_id" {
  description = "VPC of the task ENIs."
  type        = string
}

variable "subnet_ids" {
  description = "Private subnets for the tasks."
  type        = list(string)
}

variable "image" {
  description = "Full container image reference, e.g. <account>.dkr.ecr.<region>.amazonaws.com/repo:tag."
  type        = string
}

variable "cpu" {
  description = "Task CPU units (256 = 0.25 vCPU)."
  type        = number
  default     = 256
}

variable "memory" {
  description = "Task memory in MiB."
  type        = number
  default     = 512
}

variable "container_port" {
  description = "Port the application listens on."
  type        = number
}

variable "desired_count" {
  description = "Initial number of tasks. Ignored after creation when autoscaling is enabled."
  type        = number
  default     = 1
}

variable "max_count" {
  description = "Upper bound for CPU-based autoscaling. Autoscaling is disabled when equal to desired_count."
  type        = number
  default     = 1
}

variable "cpu_target_percent" {
  description = "Average CPU utilization that autoscaling keeps the service at."
  type        = number
  default     = 60
}

variable "environment" {
  description = "Plain environment variables for the container."
  type        = map(string)
  default     = {}
}

variable "secrets" {
  description = "Environment variables resolved from Secrets Manager at start-up (name => valueFrom ARN, optionally with a JSON key suffix)."
  type        = map(string)
  default     = {}
}

variable "secret_arns" {
  description = "Secrets Manager secret ARNs the execution role may read to resolve var.secrets."
  type        = list(string)
  default     = []
}

variable "task_role_policies" {
  description = "Inline IAM policy documents for the application's task role, keyed by a static policy name."
  type        = map(string)
  default     = {}
}

variable "target_group_arn" {
  description = "ALB target group to register with. Null for services without inbound HTTP traffic."
  type        = string
  default     = null
}

variable "ingress_security_group_ids" {
  description = "Security groups allowed to reach the container port, keyed by a static label."
  type        = map(string)
  default     = {}
}

variable "health_check_grace_period_seconds" {
  description = "Time for the application to start before load balancer health checks count."
  type        = number
  default     = 90
}

variable "stop_timeout_seconds" {
  description = "Time between SIGTERM and SIGKILL, so in-flight work can finish (max 120 on Fargate)."
  type        = number
  default     = 60
}

variable "log_retention_days" {
  description = "CloudWatch Logs retention for the service log group."
  type        = number
  default     = 14
}
