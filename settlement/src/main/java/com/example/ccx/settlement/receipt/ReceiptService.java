package com.example.ccx.settlement.receipt;

import com.example.ccx.settlement.entity.CapturedTransaction;
import com.example.ccx.settlement.entity.Receipt;
import com.example.ccx.settlement.entity.ReceiptStatus;
import com.example.ccx.settlement.repository.ReceiptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/**
 * Generates and uploads the per-transaction PDF receipt at settlement time,
 * and serves it back on demand. Upload failures are recorded on the
 * {@link Receipt} row as FAILED rather than thrown - a receipt that didn't
 * make it to S3 must never fail (or roll back) the settlement batch itself.
 */
@Service
public class ReceiptService {

    private static final Logger log = LoggerFactory.getLogger(ReceiptService.class);

    private final ReceiptRepository receiptRepository;
    private final ReceiptPdfGenerator pdfGenerator;
    private final S3ReceiptStore s3Store;

    public ReceiptService(ReceiptRepository receiptRepository, ReceiptPdfGenerator pdfGenerator, S3ReceiptStore s3Store) {
        this.receiptRepository = receiptRepository;
        this.pdfGenerator = pdfGenerator;
        this.s3Store = s3Store;
    }

    public void generateAndUpload(CapturedTransaction txn, UUID batchId) {
        String key = s3Store.keyFor(txn.getMerchantId(), txn.getId().toString());

        Receipt receipt = new Receipt();
        receipt.setId(UUID.randomUUID());
        receipt.setTransactionId(txn.getId());
        receipt.setMerchantId(txn.getMerchantId());
        receipt.setMerchantTxnRef(txn.getMerchantTxnRef());
        receipt.setBatchId(batchId);
        receipt.setS3Bucket(s3Store.bucket());
        receipt.setS3Key(key);
        receipt.setCreatedAt(Instant.now());

        try {
            byte[] pdf = pdfGenerator.generate(txn, batchId);
            s3Store.upload(key, pdf);
            receipt.setStatus(ReceiptStatus.UPLOADED);
            receipt.setUploadedAt(Instant.now());
            log.info("Uploaded receipt for transaction {} to s3://{}/{}", txn.getId(), s3Store.bucket(), key);
        } catch (Exception e) {
            receipt.setStatus(ReceiptStatus.FAILED);
            receipt.setErrorMessage(truncate(e.getMessage(), 1024));
            log.warn("Failed to generate/upload receipt for transaction {} - settlement continues: {}",
                    txn.getId(), e.getMessage());
        }

        receiptRepository.save(receipt);
    }

    /** @throws ReceiptNotFoundException if no uploaded receipt exists for this transaction. */
    public ReceiptDownload download(String merchantId, String merchantTxnRef) {
        Receipt receipt = receiptRepository.findByMerchantIdAndMerchantTxnRef(merchantId, merchantTxnRef)
                .orElseThrow(() -> new ReceiptNotFoundException(
                        "No receipt for merchant " + merchantId + " / " + merchantTxnRef));

        if (receipt.getStatus() != ReceiptStatus.UPLOADED) {
            throw new ReceiptNotFoundException(
                    "Receipt for merchant " + merchantId + " / " + merchantTxnRef + " is " + receipt.getStatus()
                            + " - not available for download");
        }

        byte[] pdf = s3Store.download(receipt.getS3Key());
        String fileName = "receipt-" + receipt.getTransactionId() + ".pdf";
        return new ReceiptDownload(pdf, fileName);
    }

    private static String truncate(String message, int maxLength) {
        if (message == null) {
            return null;
        }
        return message.length() <= maxLength ? message : message.substring(0, maxLength);
    }

    public record ReceiptDownload(byte[] bytes, String fileName) {
    }
}
