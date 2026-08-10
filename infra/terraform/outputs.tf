output "application_id" {
  description = "Set as FEATURE_FLAGS_APPLICATION_ID for every service that uses feature flags (gateway, orchestrator, fraud-engine)."
  value       = aws_appconfig_application.ccx.id
}

output "environment_id" {
  description = "Set as FEATURE_FLAGS_ENVIRONMENT_ID."
  value       = aws_appconfig_environment.this.environment_id
}

output "configuration_profile_id" {
  description = "Set as FEATURE_FLAGS_PROFILE_ID."
  value       = aws_appconfig_configuration_profile.flags.configuration_profile_id
}

output "iam_policy_arn" {
  description = "Attach to whichever IAM identity your services run as (local CLI profile user, EC2/ECS/EKS role, ...)."
  value       = aws_iam_policy.appconfig_read.arn
}

output "receipts_bucket_name" {
  description = "Set as SETTLEMENT_RECEIPTS_BUCKET for the settlement service."
  value       = aws_s3_bucket.receipts.bucket
}

output "receipts_iam_policy_arn" {
  description = "Attach to whichever IAM identity the settlement service runs as - grants PutObject/GetObject on the receipts bucket."
  value       = aws_iam_policy.receipts_rw.arn
}

output "env_export_snippet" {
  description = "Paste-able shell snippet to export everything each service's application.yml expects."
  value       = <<-EOT
    export FEATURE_FLAGS_AWS_ENABLED=true
    export AWS_REGION=${var.aws_region}
    export FEATURE_FLAGS_APPLICATION_ID=${aws_appconfig_application.ccx.id}
    export FEATURE_FLAGS_ENVIRONMENT_ID=${aws_appconfig_environment.this.environment_id}
    export FEATURE_FLAGS_PROFILE_ID=${aws_appconfig_configuration_profile.flags.configuration_profile_id}
    export SETTLEMENT_RECEIPTS_BUCKET=${aws_s3_bucket.receipts.bucket}
  EOT
}
