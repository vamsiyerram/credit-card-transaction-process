package com.example.ccx.settlement.receipt;

import com.example.ccx.settlement.entity.CapturedTransaction;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Renders a one-page PDF receipt for a single settled transaction. Deliberately
 * simple layout (no logo/table library) - this is a settlement confirmation,
 * not a customer-facing invoice template.
 */
@Component
public class ReceiptPdfGenerator {

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);

    public byte[] generate(CapturedTransaction txn, UUID batchId) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);

            PDFont titleFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDFont labelFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDFont valueFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float margin = 60f;
                float y = page.getMediaBox().getHeight() - 80f;
                float labelWidth = 150f;

                cs.beginText();
                cs.setFont(titleFont, 20);
                cs.newLineAtOffset(margin, y);
                cs.showText("Payment Receipt");
                cs.endText();
                y -= 40f;

                cs.setStrokingColor(0.6f, 0.6f, 0.6f);
                cs.moveTo(margin, y);
                cs.lineTo(page.getMediaBox().getWidth() - margin, y);
                cs.stroke();
                y -= 30f;

                y = row(cs, labelFont, valueFont, margin, labelWidth, y, "Transaction ID", txn.getId().toString());
                y = row(cs, labelFont, valueFont, margin, labelWidth, y, "Merchant", txn.getMerchantId());
                y = row(cs, labelFont, valueFont, margin, labelWidth, y, "Merchant Txn Ref", txn.getMerchantTxnRef());
                y = row(cs, labelFont, valueFont, margin, labelWidth, y, "Amount",
                        txn.getCurrency() + " " + txn.getAmount().toPlainString());
                y = row(cs, labelFont, valueFont, margin, labelWidth, y, "Captured At",
                        TIMESTAMP_FORMAT.format(txn.getCapturedAt()));
                y = row(cs, labelFont, valueFont, margin, labelWidth, y, "Settled At",
                        txn.getSettledAt() != null ? TIMESTAMP_FORMAT.format(txn.getSettledAt()) : "-");
                y = row(cs, labelFont, valueFont, margin, labelWidth, y, "Settlement Batch", batchId.toString());
                y = row(cs, labelFont, valueFont, margin, labelWidth, y, "Status", "SETTLED");

                y -= 20f;
                cs.beginText();
                cs.setFont(valueFont, 9);
                cs.newLineAtOffset(margin, y);
                cs.showText("This receipt confirms the transaction cleared the network settlement cutoff above.");
                cs.endText();
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate receipt PDF for transaction " + txn.getId(), e);
        }
    }

    private float row(PDPageContentStream cs, PDFont labelFont, PDFont valueFont,
                       float margin, float labelWidth, float y, String label, String value) throws IOException {
        cs.beginText();
        cs.setFont(labelFont, 11);
        cs.newLineAtOffset(margin, y);
        cs.showText(label + ":");
        cs.endText();

        cs.beginText();
        cs.setFont(valueFont, 11);
        cs.newLineAtOffset(margin + labelWidth, y);
        cs.showText(value);
        cs.endText();

        return y - 22f;
    }
}
