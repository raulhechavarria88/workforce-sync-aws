variable "name" {
  description = "Prefix for the bucket and queue names."
  type        = string
}

variable "key_prefix" {
  description = "Only objects under this prefix trigger an import."
  type        = string
  default     = "inbound/"
}

variable "key_suffix" {
  description = "Only objects with this suffix trigger an import."
  type        = string
  default     = ".csv"
}

variable "visibility_timeout_seconds" {
  description = "How long a received message stays hidden; must exceed the longest expected import."
  type        = number
  default     = 300
}

variable "max_receive_count" {
  description = "Deliveries before a message is moved to the dead-letter queue."
  type        = number
  default     = 5
}

variable "noncurrent_version_expiration_days" {
  description = "Days to keep overwritten or deleted object versions."
  type        = number
  default     = 30
}

variable "force_destroy" {
  description = "Allow Terraform to delete the bucket even when it still contains objects."
  type        = bool
  default     = false
}
