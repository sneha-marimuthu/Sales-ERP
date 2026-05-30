package com.saleserp.order.mapper;

import com.saleserp.order.dto.InvoiceItemResponse;
import com.saleserp.order.dto.InvoiceResponse;
import com.saleserp.order.entity.Invoice;
import com.saleserp.order.entity.InvoiceItem;
import java.util.Comparator;
import org.springframework.stereotype.Component;

@Component
public class InvoiceMapper {

    public InvoiceResponse toResponse(Invoice invoice) {
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                invoice.getOrderId(),
                invoice.getCustomerId(),
                invoice.getCustomerName(),
                invoice.getCustomerEmail(),
                invoice.getStatus(),
                invoice.getSubtotal(),
                invoice.getGstTotal(),
                invoice.getTotalAmount(),
                invoice.getIssuedAt(),
                invoice.getDueAt(),
                invoice.getPaidAt(),
                invoice.getCreatedAt(),
                invoice.getUpdatedAt(),
                invoice.getItems()
                        .stream()
                        .sorted(Comparator.comparing(InvoiceItem::getId, Comparator.nullsLast(Long::compareTo)))
                        .map(this::toResponse)
                        .toList()
        );
    }

    private InvoiceItemResponse toResponse(InvoiceItem item) {
        return new InvoiceItemResponse(
                item.getId(),
                item.getProductId(),
                item.getProductName(),
                item.getSku(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getTaxableAmount(),
                item.getGstPercent(),
                item.getGstAmount(),
                item.getLineTotal()
        );
    }
}
