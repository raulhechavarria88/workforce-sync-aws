variable "region" {
  description = "AWS region of the environment."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Short project name; must match the bootstrap stack."
  type        = string
  default     = "wfs"
}

variable "environment" {
  description = "Environment name."
  type        = string
  default     = "dev"
}

variable "image_tag" {
  description = "Immutable image tag (git SHA) deployed for both services."
  type        = string

  validation {
    condition     = can(regex("^[A-Za-z0-9._-]{1,128}$", var.image_tag))
    error_message = "image_tag must be a valid Docker tag."
  }
}

variable "vpc_cidr" {
  description = "CIDR block of the environment VPC."
  type        = string
  default     = "10.20.0.0/16"
}

variable "az_count" {
  description = "Number of availability zones to use."
  type        = number
  default     = 2
}

variable "enable_nat_gateway" {
  description = "Add a NAT gateway for general outbound internet access (not needed by the services)."
  type        = bool
  default     = false
}

variable "certificate_arn" {
  description = "ACM certificate ARN for HTTPS on the load balancer; null serves HTTP only."
  type        = string
  default     = null
}

variable "alarm_email" {
  description = "Email address for alarm notifications; null disables the subscription."
  type        = string
  default     = null
}

variable "api_desired_count" {
  description = "Minimum number of API tasks."
  type        = number
  default     = 1
}

variable "api_max_count" {
  description = "Maximum number of API tasks under CPU autoscaling."
  type        = number
  default     = 2
}

variable "db_instance_class" {
  description = "RDS instance class."
  type        = string
  default     = "db.t4g.micro"
}

variable "db_multi_az" {
  description = "Run RDS with a standby in a second availability zone."
  type        = bool
  default     = false
}

variable "disposable" {
  description = "Allow the environment to be destroyed without snapshots or deletion protection. Suitable for dev only."
  type        = bool
  default     = true
}
