package com.saleserp.order.exception;

import com.saleserp.order.entity.InvoiceStatus;

public class InvalidInvoiceStatusException extends RuntimeException {

    public InvalidInvoiceStatusException(InvoiceStatus currentStatus, InvoiceStatus requestedStatus) {
        super("Cannot move invoice from " + currentStatus + " to " + requestedStatus);
    }
}
