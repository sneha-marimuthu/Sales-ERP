package com.saleserp.order.repository;

import com.saleserp.order.entity.Invoice;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<Invoice> findWithItemsById(Long id);

    @EntityGraph(attributePaths = "items")
    Optional<Invoice> findWithItemsByInvoiceNumberIgnoreCase(String invoiceNumber);

    @EntityGraph(attributePaths = "items")
    Optional<Invoice> findWithItemsByOrderId(Long orderId);

    boolean existsByOrderId(Long orderId);

    long countByCreatedAtBetween(Instant startInclusive, Instant endExclusive);

    @EntityGraph(attributePaths = "items")
    List<Invoice> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "items")
    List<Invoice> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}
