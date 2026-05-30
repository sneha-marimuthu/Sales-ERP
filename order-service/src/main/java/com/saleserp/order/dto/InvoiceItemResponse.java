package com.saleserp.order.dto;

import java.math.BigDecimal;

public record InvoiceItemResponse(
        Long id,
        Long productId,
        String productName,
        String sku,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal taxableAmount,
        BigDecimal gstPercent,
        BigDecimal gstAmount,
        BigDecimal lineTotal
) {
}
