package com.saleserp.order.dto;

import java.math.BigDecimal;

public record InvoiceDashboardResponse(
        long totalInvoices,
        long issuedInvoices,
        long paidInvoices,
        long cancelledInvoices,
        BigDecimal totalRevenue,
        BigDecimal paidRevenue,
        BigDecimal outstandingRevenue,
        BigDecimal gstCollected
) {
}
