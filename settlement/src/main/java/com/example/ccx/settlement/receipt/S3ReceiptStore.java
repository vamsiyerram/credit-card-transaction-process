package com.example.ccx.settlement.receipt;

import com.example.ccx.settlement.config.ReceiptsProperties;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/** Thin wrapper around {@link S3Client} for receipt PDFs - keeps the AWS SDK types out of the service layer. */
@Component
public class S3ReceiptStore {

    private final S3Client s3Client;
    private final ReceiptsProperties properties;

    public S3ReceiptStore(S3Client s3Client, ReceiptsProperties properties) {
        this.s3Client = s3Client;
        this.properties = properties;
    }

    public String bucket() {
        return properties.getBucket();
    }

    public String keyFor(String merchantId, String transactionId) {
        return "%s/%s/%s.pdf".formatted(properties.getKeyPrefix(), merchantId, transactionId);
    }

    public void upload(String key, byte[] pdfBytes) {
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(properties.getBucket())
                        .key(key)
                        .contentType("application/pdf")
                        .build(),
                RequestBody.fromBytes(pdfBytes));
    }

    /** @throws ReceiptNotFoundException if the object doesn't exist in the bucket. */
    public byte[] download(String key) {
        try {
            ResponseBytes<GetObjectResponse> response = s3Client.getObjectAsBytes(
                    GetObjectRequest.builder().bucket(properties.getBucket()).key(key).build());
            return response.asByteArray();
        } catch (NoSuchKeyException e) {
            throw new ReceiptNotFoundException("Receipt object not found in S3: " + key, e);
        }
    }
}
