variable "name" {
  description = "Prefix for the IAM role names."
  type        = string
}

variable "github_repository" {
  description = "Repository allowed to assume the roles, as owner/name."
  type        = string

  validation {
    condition     = can(regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$", var.github_repository))
    error_message = "github_repository must look like owner/name."
  }
}

variable "deploy_environments" {
  description = "GitHub environments whose jobs may assume the deploy role."
  type        = list(string)
  default     = ["dev"]
}

variable "create_oidc_provider" {
  description = "Create the GitHub OIDC provider. Set false when the account already has one."
  type        = bool
  default     = true
}

variable "state_bucket_arn" {
  description = "Terraform state bucket the roles need to read and lock."
  type        = string
}

variable "managed_name_prefixes" {
  description = "Name prefixes of IAM roles and policies that the deploy role may manage. Must not match the deploy role itself."
  type        = list(string)

  validation {
    condition     = length(var.managed_name_prefixes) > 0 && alltrue([for p in var.managed_name_prefixes : length(p) >= 3])
    error_message = "Provide at least one prefix of three or more characters."
  }
}
