package com.saleserp.order.dto;

import com.saleserp.order.entity.InvoiceStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateInvoiceStatusRequest(
        @NotNull(message = "Invoice status is required")
        InvoiceStatus status
) {
}
