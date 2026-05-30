package com.saleserp.order.service;

import com.saleserp.order.entity.Invoice;
import com.saleserp.order.entity.InvoiceItem;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class InvoicePdfService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy")
            .withZone(ZoneOffset.UTC);

    public byte[] render(Invoice invoice) {
        List<String> lines = new ArrayList<>();
        lines.add("Wholesale ERP Invoice");
        lines.add("Invoice Number: " + invoice.getInvoiceNumber());
        lines.add("Invoice Date: " + DATE_FORMAT.format(invoice.getIssuedAt()));
        lines.add("Status: " + invoice.getStatus());
        lines.add("Order: #" + invoice.getOrderId());
        lines.add("Customer: " + invoice.getCustomerName() + " <" + invoice.getCustomerEmail() + ">");
        lines.add("");
        lines.add("Items");
        for (InvoiceItem item : invoice.getItems()) {
            lines.add(item.getProductName() + " (" + item.getSku() + ")");
            lines.add("  Qty " + item.getQuantity()
                    + " x " + money(item.getUnitPrice())
                    + " | GST " + item.getGstPercent() + "%"
                    + " | Total " + money(item.getLineTotal()));
        }
        lines.add("");
        lines.add("Subtotal: " + money(invoice.getSubtotal()));
        lines.add("GST: " + money(invoice.getGstTotal()));
        lines.add("Total: " + money(invoice.getTotalAmount()));

        String content = buildContent(lines);
        return buildPdf(content);
    }

    private String buildContent(List<String> lines) {
        StringBuilder content = new StringBuilder();
        content.append("BT\n/F1 12 Tf\n50 790 Td\n16 TL\n");
        for (String line : lines) {
            content.append("(").append(escape(line)).append(") Tj\nT*\n");
        }
        content.append("ET\n");
        return content.toString();
    }

    private byte[] buildPdf(String content) {
        List<String> objects = List.of(
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
                "<< /Length " + content.getBytes(StandardCharsets.ISO_8859_1).length + " >>\nstream\n" + content + "endstream"
        );

        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(pdf.toString().getBytes(StandardCharsets.ISO_8859_1).length);
            pdf.append(i + 1).append(" 0 obj\n").append(objects.get(i)).append("\nendobj\n");
        }
        int xrefOffset = pdf.toString().getBytes(StandardCharsets.ISO_8859_1).length;
        pdf.append("xref\n0 ").append(objects.size() + 1).append("\n");
        pdf.append("0000000000 65535 f \n");
        for (Integer offset : offsets) {
            pdf.append(String.format(Locale.ROOT, "%010d 00000 n \n", offset));
        }
        pdf.append("trailer\n<< /Size ").append(objects.size() + 1).append(" /Root 1 0 R >>\n");
        pdf.append("startxref\n").append(xrefOffset).append("\n%%EOF");
        return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private String money(BigDecimal amount) {
        return String.format(Locale.ROOT, "%.2f", amount);
    }
}
