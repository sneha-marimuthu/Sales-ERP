package com.saleserp.order.dto;

import com.saleserp.order.entity.InvoiceStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record InvoiceResponse(
        Long id,
        String invoiceNumber,
        Long orderId,
        Long customerId,
        String customerName,
        String customerEmail,
        InvoiceStatus status,
        BigDecimal subtotal,
        BigDecimal gstTotal,
        BigDecimal totalAmount,
        Instant issuedAt,
        Instant dueAt,
        Instant paidAt,
        Instant createdAt,
        Instant updatedAt,
        List<InvoiceItemResponse> items
) {
}
