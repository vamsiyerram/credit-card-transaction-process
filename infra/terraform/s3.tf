# Settlement receipt storage. Bucket names are globally unique across all of
# AWS, so a random suffix is appended rather than hardcoding one - see
# outputs.tf for the value to export as SETTLEMENT_RECEIPTS_BUCKET.
resource "random_id" "receipts_bucket_suffix" {
  byte_length = 4
}

resource "aws_s3_bucket" "receipts" {
  bucket = "${var.receipts_bucket_prefix}-${random_id.receipts_bucket_suffix.hex}"
}

resource "aws_s3_bucket_public_access_block" "receipts" {
  bucket = aws_s3_bucket.receipts.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "receipts" {
  bucket = aws_s3_bucket.receipts.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

# Write (settlement, generating receipts) + read (any service/API consumer
# downloading them) in one policy - split into two if you need to hand
# narrower access to different identities.
data "aws_iam_policy_document" "receipts_rw" {
  statement {
    sid    = "ReadWriteSettlementReceipts"
    effect = "Allow"
    actions = [
      "s3:PutObject",
      "s3:GetObject",
    ]
    resources = ["${aws_s3_bucket.receipts.arn}/*"]
  }
}

resource "aws_iam_policy" "receipts_rw" {
  name        = "${var.app_name}-settlement-receipts-rw"
  description = "Read/write access to the ${var.app_name} settlement receipts bucket"
  policy      = data.aws_iam_policy_document.receipts_rw.json
}
