# Read-only access to this application's AppConfig data. Attach this policy to
# whatever identity your services actually run as - a local AWS CLI profile's
# IAM user for local dev, or an EC2/ECS/EKS task role in a real deployment.
# Not attached to anything by default: we don't know your runtime identity.
data "aws_iam_policy_document" "appconfig_read" {
  statement {
    sid    = "ReadFeatureFlagsConfiguration"
    effect = "Allow"
    actions = [
      "appconfig:StartConfigurationSession",
      "appconfig:GetLatestConfiguration",
    ]
    resources = [
      aws_appconfig_application.ccx.arn,
      "${aws_appconfig_application.ccx.arn}/*",
    ]
  }
}

resource "aws_iam_policy" "appconfig_read" {
  name        = "${var.app_name}-feature-flags-read"
  description = "Read-only access to the ${var.app_name} AppConfig feature-flags configuration profile"
  policy      = data.aws_iam_policy_document.appconfig_read.json
}
