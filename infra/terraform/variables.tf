variable "aws_region" {
  description = "AWS region to create the AppConfig application in. Uses your default AWS CLI profile's credentials - no keys are stored in this repo."
  type        = string
  default     = "us-east-1"
}

variable "app_name" {
  description = "Name of the AppConfig application."
  type        = string
  default     = "credit-card-transaction-process"
}

variable "environment_name" {
  description = "Name of the AppConfig environment (e.g. local, dev, staging, prod). Each service points at exactly one environment via FEATURE_FLAGS_ENVIRONMENT_ID."
  type        = string
  default     = "local"
}

variable "receipts_bucket_prefix" {
  description = "Prefix for the settlement receipts S3 bucket name. A random suffix is appended since S3 bucket names must be globally unique."
  type        = string
  default     = "ccx-settlement-receipts"
}
