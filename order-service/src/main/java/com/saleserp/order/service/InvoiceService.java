package com.saleserp.order.service;

import com.saleserp.order.dto.InvoiceDashboardResponse;
import com.saleserp.order.dto.InvoiceResponse;
import com.saleserp.order.entity.InvoiceStatus;
import java.util.List;

public interface InvoiceService {

    InvoiceResponse generateFromOrder(Long orderId, String authorizationHeader);

    List<InvoiceResponse> getInvoices();

    InvoiceResponse getInvoice(Long invoiceId);

    InvoiceResponse getInvoiceByNumber(String invoiceNumber);

    InvoiceResponse updateStatus(Long invoiceId, InvoiceStatus status);

    byte[] renderPdf(Long invoiceId);

    InvoiceDashboardResponse getDashboard();
}
