# AWS AppConfig + Settlement Receipts - Terraform

Provisions two independent pieces of AWS infra:

- **AppConfig** (`appconfig.tf`) - the resources the `feature-flags` module
  reads at runtime: an Application, an Environment, a freeform-JSON
  Configuration Profile holding the flag set, an initial hosted configuration
  version, and an immediate ("AllAtOnce") deployment of it, plus a read-only
  IAM policy.
- **S3 receipts bucket** (`s3.tf`) - the bucket the `settlement` service
  uploads payment receipt PDFs to (and reads them back from for its
  `GET /settlement/receipts/{merchantId}/{merchantTxnRef}` endpoint), with
  public access blocked, SSE-S3 default encryption, and a read/write IAM
  policy.

This was written without access to an AWS account or credentials in the
building environment - it has not been `terraform apply`'d. Review it before
you run it, same as you would any Terraform you didn't write yourself.

## Apply it

Requires your own AWS credentials (CLI profile, SSO, or env vars) and
Terraform >= 1.5.

```bash
cd infra/terraform
terraform init
terraform plan
terraform apply
```

## Wire it into the services

```bash
terraform output env_export_snippet
```

prints ready-to-export shell variables (`FEATURE_FLAGS_AWS_ENABLED`,
`AWS_REGION`, `FEATURE_FLAGS_APPLICATION_ID`, `FEATURE_FLAGS_ENVIRONMENT_ID`,
`FEATURE_FLAGS_PROFILE_ID`, `SETTLEMENT_RECEIPTS_BUCKET`) matching what
`gateway`, `orchestrator`, `fraud-engine`, and `settlement`'s
`application.yml` already expect. `source` that output before starting those
services.

For AppConfig: the three flag-consuming services poll AWS instead of the
bundled local JSON fallback - no code or config file changes needed either
way, since both paths implement the same `FeatureFlagService` interface. Also
attach the `iam_policy_arn` output to whatever IAM identity actually runs
those JVMs (a local CLI profile's IAM user for this demo; an EC2/ECS/EKS role
in a real deployment) - the services need `appconfig:StartConfigurationSession`
and `appconfig:GetLatestConfiguration` on this application, nothing else.

For receipts: without `SETTLEMENT_RECEIPTS_BUCKET` set, `settlement` still
boots and settles batches fine - only receipt upload/download fails
per-transaction (see `settlement`'s `ReceiptService`). Attach the
`receipts_iam_policy_arn` output to whatever identity runs `settlement` - it
needs `s3:PutObject` and `s3:GetObject` on the bucket, nothing else.

## Changing a flag afterward

Edit `locals.flags_config` in `appconfig.tf` (keeping it in sync with
`feature-flags/src/main/resources/feature-flags-default.json`, which is what
every service falls back to if AppConfig is ever unreachable), then:

```bash
terraform apply
```

This creates a new hosted configuration version and a new immediate
deployment. Each service's `AppConfigFeatureFlagService` picks it up on its
next poll (`poll-interval-seconds`, default 45s) - no restart needed.

## Tearing down

```bash
terraform destroy
```
