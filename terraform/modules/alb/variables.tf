variable "name" {
  description = "Prefix used for resource names (32 characters at most for the load balancer)."
  type        = string
}

variable "vpc_id" {
  description = "VPC that hosts the load balancer and targets."
  type        = string
}

variable "subnet_ids" {
  description = "Public subnets for the internet-facing load balancer."
  type        = list(string)
}

variable "target_port" {
  description = "Container port the target group forwards to."
  type        = number
}

variable "health_check_path" {
  description = "HTTP path used by the target group health check."
  type        = string
  default     = "/actuator/health/readiness"
}

variable "certificate_arn" {
  description = "ACM certificate for HTTPS. When null the load balancer serves plain HTTP only."
  type        = string
  default     = null
}

variable "allowed_cidrs" {
  description = "IPv4 ranges allowed to reach the load balancer."
  type        = list(string)
  default     = ["0.0.0.0/0"]
}

variable "deletion_protection" {
  description = "Protect the load balancer from deletion."
  type        = bool
  default     = false
}
