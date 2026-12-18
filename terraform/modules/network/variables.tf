variable "name" {
  description = "Prefix used for resource names."
  type        = string
}

variable "cidr_block" {
  description = "IPv4 CIDR block of the VPC."
  type        = string
  default     = "10.20.0.0/16"
}

variable "availability_zones" {
  description = "Availability zones to spread subnets across (at least two, required by the ALB and RDS)."
  type        = list(string)

  validation {
    condition     = length(var.availability_zones) >= 2
    error_message = "At least two availability zones are required."
  }
}

variable "enable_nat_gateway" {
  description = "Create a single NAT gateway for general outbound internet access from private subnets."
  type        = bool
  default     = false
}

variable "interface_endpoint_services" {
  description = "AWS services reachable privately through interface VPC endpoints (short names, e.g. \"sqs\")."
  type        = set(string)
  default     = ["ecr.api", "ecr.dkr", "logs", "secretsmanager", "sqs"]
}

variable "interface_endpoint_az_count" {
  description = "Number of availability zones that get interface endpoint ENIs. One keeps dev cheap; use all AZs in production."
  type        = number
  default     = 1

  validation {
    condition     = var.interface_endpoint_az_count >= 1
    error_message = "interface_endpoint_az_count must be at least 1."
  }
}
