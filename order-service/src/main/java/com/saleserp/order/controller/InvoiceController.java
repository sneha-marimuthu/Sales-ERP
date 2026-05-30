package com.saleserp.order.controller;

import com.saleserp.order.dto.ApiResponse;
import com.saleserp.order.dto.InvoiceDashboardResponse;
import com.saleserp.order.dto.InvoiceResponse;
import com.saleserp.order.dto.UpdateInvoiceStatusRequest;
import com.saleserp.order.service.InvoiceService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @PostMapping("/orders/{orderId}")
    public ResponseEntity<ApiResponse<InvoiceResponse>> generateFromOrder(
            @PathVariable Long orderId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader
    ) {
        InvoiceResponse invoice = invoiceService.generateFromOrder(orderId, authorizationHeader);
        return ResponseEntity.created(URI.create("/invoices/" + invoice.id()))
                .body(ApiResponse.success("Invoice generated", invoice));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getInvoices() {
        return ResponseEntity.ok(ApiResponse.success("Invoices fetched", invoiceService.getInvoices()));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<InvoiceDashboardResponse>> getDashboard() {
        return ResponseEntity.ok(ApiResponse.success("Invoice metrics fetched", invoiceService.getDashboard()));
    }

    @GetMapping("/number/{invoiceNumber}")
    public ResponseEntity<ApiResponse<InvoiceResponse>> getByNumber(@PathVariable String invoiceNumber) {
        return ResponseEntity.ok(ApiResponse.success("Invoice fetched", invoiceService.getInvoiceByNumber(invoiceNumber)));
    }

    @GetMapping("/{invoiceId}")
    public ResponseEntity<ApiResponse<InvoiceResponse>> getById(@PathVariable Long invoiceId) {
        return ResponseEntity.ok(ApiResponse.success("Invoice fetched", invoiceService.getInvoice(invoiceId)));
    }

    @PutMapping("/{invoiceId}/status")
    public ResponseEntity<ApiResponse<InvoiceResponse>> updateStatus(
            @PathVariable Long invoiceId,
            @Valid @RequestBody UpdateInvoiceStatusRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Invoice status updated",
                invoiceService.updateStatus(invoiceId, request.status())
        ));
    }

    @GetMapping("/{invoiceId}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable Long invoiceId) {
        InvoiceResponse invoice = invoiceService.getInvoice(invoiceId);
        byte[] pdf = invoiceService.renderPdf(invoiceId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(invoice.invoiceNumber() + ".pdf")
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(pdf);
    }
}
