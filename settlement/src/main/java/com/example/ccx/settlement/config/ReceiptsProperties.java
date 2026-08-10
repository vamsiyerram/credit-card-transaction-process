package com.example.ccx.settlement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "settlement.receipts.s3")
public class ReceiptsProperties {

    /** S3 bucket receipts are uploaded to. Must already exist - see infra/terraform/s3.tf. */
    private String bucket;

    /** AWS region the bucket lives in. */
    private String region = "us-east-1";

    /** Key prefix every receipt object is stored under, e.g. "receipts". */
    private String keyPrefix = "receipts";

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }
}
