package com.example.ccx.settlement.entity;

public enum ReceiptStatus {
    /** PDF generated but the S3 upload hasn't been confirmed yet. */
    PENDING,
    /** PDF generated and confirmed present at {@code s3Bucket}/{@code s3Key}. */
    UPLOADED,
    /** Generation or upload failed; see {@code errorMessage}. Not retried automatically. */
    FAILED
}
