package com.saleserp.order.service;

import com.saleserp.order.repository.InvoiceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class InvoiceNumberGenerator {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private final InvoiceRepository invoiceRepository;
    private final Clock clock;

    @Autowired
    public InvoiceNumberGenerator(InvoiceRepository invoiceRepository) {
        this(invoiceRepository, Clock.systemUTC());
    }

    InvoiceNumberGenerator(InvoiceRepository invoiceRepository, Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.clock = clock;
    }

    public String nextInvoiceNumber() {
        LocalDate today = LocalDate.now(clock);
        Instant start = today.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant end = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        long sequence = invoiceRepository.countByCreatedAtBetween(start, end) + 1;
        return "INV-" + DATE_FORMAT.format(today) + "-" + String.format("%06d", sequence);
    }
}
