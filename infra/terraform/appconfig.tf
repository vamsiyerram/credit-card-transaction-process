# Keep this in sync with feature-flags/src/main/resources/feature-flags-default.json -
# that file is what every service falls back to locally until this stack is
# applied (or if AppConfig becomes unreachable at runtime). Same flags, same
# shape, so switching feature-flags.aws.enabled on/off never changes behavior
# by itself.
locals {
  flags_config = {
    flags = {
      fraud-scoring-strategy = {
        enabled = true
        variants = [
          { name = "v1-threshold", weight = 70 },
          { name = "v2-weighted", weight = 30 },
        ]
        defaultVariant = "v1-threshold"
      }
      fraud-fail-policy = {
        enabled = true
        variants = [
          { name = "OPEN", weight = 100 },
        ]
        defaultVariant = "OPEN"
      }
      gateway-rate-limit-profile = {
        enabled = true
        variants = [
          { name = "standard", weight = 80 },
          { name = "strict", weight = 20 },
        ]
        defaultVariant = "standard"
      }
    }
  }
}

resource "aws_appconfig_application" "ccx" {
  name        = var.app_name
  description = "Credit card transaction processing platform - shared feature flags / A-B testing config"
}

resource "aws_appconfig_environment" "this" {
  application_id = aws_appconfig_application.ccx.id
  name           = var.environment_name
}

resource "aws_appconfig_configuration_profile" "flags" {
  application_id = aws_appconfig_application.ccx.id
  name           = "feature-flags"
  location_uri   = "hosted"

  # Freeform JSON rather than AppConfig's built-in "feature flag" profile type -
  # the built-in type doesn't support weighted-variant A/B bucketing natively,
  # only a flat enabled/attributes shape. Percentage-based rollout is our own
  # bucketing logic (see feature-flags module) layered on top of a plain JSON blob.
  type = "AWS.Freeform"
}

resource "aws_appconfig_hosted_configuration_version" "flags_v1" {
  application_id           = aws_appconfig_application.ccx.id
  configuration_profile_id = aws_appconfig_configuration_profile.flags.configuration_profile_id
  content_type = "application/json"
  content      = jsonencode(local.flags_config)

  description = "Initial feature flag set: fraud-scoring-strategy, fraud-fail-policy, gateway-rate-limit-profile"
}

resource "aws_appconfig_deployment" "flags_v1" {
  application_id           = aws_appconfig_application.ccx.id
  environment_id           = aws_appconfig_environment.this.environment_id
  configuration_profile_id = aws_appconfig_configuration_profile.flags.configuration_profile_id
  configuration_version    = aws_appconfig_hosted_configuration_version.flags_v1.version_number

  # Predefined strategy: deploys immediately, no bake time - right call for a
  # dev/local environment where you want a flag change to show up on the next
  # poll, not gradually rolled out over minutes. Use a slower strategy
  # (e.g. AppConfig.Linear50PercentEvery30Seconds) for a real prod environment.
  deployment_strategy_id = "AppConfig.AllAtOnce"

  description = "Deploy feature-flags v1 to ${var.environment_name}"
}
