variable "region" {
  description = "AWS region for the shared resources."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Short project name used as a resource prefix."
  type        = string
  default     = "wfs"
}

variable "github_repository" {
  description = "GitHub repository that deploys this project, as owner/name."
  type        = string
}

variable "create_github_oidc_provider" {
  description = "Create the account-wide GitHub OIDC provider. Set false if it already exists."
  type        = bool
  default     = true
}

variable "environments" {
  description = "Environments (and matching GitHub environments) that may deploy."
  type        = list(string)
  default     = ["dev"]
}

variable "service_names" {
  description = "Services that get an ECR repository."
  type        = set(string)
  default     = ["employee-api", "sync-worker"]
}
