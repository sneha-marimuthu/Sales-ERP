package com.saleserp.order.exception;

public class DuplicateInvoiceException extends RuntimeException {

    public DuplicateInvoiceException(Long orderId) {
        super("Invoice already exists for order: " + orderId);
    }
}
