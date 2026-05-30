package com.saleserp.order.service;

import com.saleserp.order.client.ProductCatalogClient;
import com.saleserp.order.client.ProductResponse;
import com.saleserp.order.dto.AuthenticatedUser;
import com.saleserp.order.dto.InvoiceDashboardResponse;
import com.saleserp.order.dto.InvoiceResponse;
import com.saleserp.order.entity.Invoice;
import com.saleserp.order.entity.InvoiceItem;
import com.saleserp.order.entity.InvoiceStatus;
import com.saleserp.order.entity.OrderItem;
import com.saleserp.order.entity.OrderStatus;
import com.saleserp.order.entity.SalesOrder;
import com.saleserp.order.exception.DuplicateInvoiceException;
import com.saleserp.order.exception.InvalidInvoiceStatusException;
import com.saleserp.order.exception.InvalidOrderException;
import com.saleserp.order.exception.InvoiceNotFoundException;
import com.saleserp.order.exception.OrderNotFoundException;
import com.saleserp.order.exception.UnauthorizedOrderAccessException;
import com.saleserp.order.mapper.InvoiceMapper;
import com.saleserp.order.repository.InvoiceRepository;
import com.saleserp.order.repository.OrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class InvoiceServiceImpl implements InvoiceService {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final Map<InvoiceStatus, Set<InvoiceStatus>> ALLOWED_TRANSITIONS =
            new EnumMap<>(InvoiceStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(InvoiceStatus.DRAFT, Set.of(InvoiceStatus.ISSUED, InvoiceStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.ISSUED, Set.of(InvoiceStatus.PAID, InvoiceStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.PAID, Set.of());
        ALLOWED_TRANSITIONS.put(InvoiceStatus.CANCELLED, Set.of());
    }

    private final InvoiceRepository invoiceRepository;
    private final OrderRepository orderRepository;
    private final ProductCatalogClient productCatalogClient;
    private final CustomerService customerService;
    private final AuthenticatedUserService authenticatedUserService;
    private final InvoiceNumberGenerator invoiceNumberGenerator;
    private final InvoiceMapper invoiceMapper;
    private final InvoicePdfService invoicePdfService;

    public InvoiceServiceImpl(
            InvoiceRepository invoiceRepository,
            OrderRepository orderRepository,
            ProductCatalogClient productCatalogClient,
            CustomerService customerService,
            AuthenticatedUserService authenticatedUserService,
            InvoiceNumberGenerator invoiceNumberGenerator,
            InvoiceMapper invoiceMapper,
            InvoicePdfService invoicePdfService
    ) {
        this.invoiceRepository = invoiceRepository;
        this.orderRepository = orderRepository;
        this.productCatalogClient = productCatalogClient;
        this.customerService = customerService;
        this.authenticatedUserService = authenticatedUserService;
        this.invoiceNumberGenerator = invoiceNumberGenerator;
        this.invoiceMapper = invoiceMapper;
        this.invoicePdfService = invoicePdfService;
    }

    @Override
    public InvoiceResponse generateFromOrder(Long orderId, String authorizationHeader) {
        if (invoiceRepository.existsByOrderId(orderId)) {
            throw new DuplicateInvoiceException(orderId);
        }

        SalesOrder order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        ensureCanView(order.getUserId());
        ensureOrderCanBeInvoiced(order);

        AuthenticatedUser customer = customerService.getCustomer(order.getUserId());
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(invoiceNumberGenerator.nextInvoiceNumber());
        invoice.setOrderId(order.getId());
        invoice.setCustomerId(customer.id());
        invoice.setCustomerName(customer.name());
        invoice.setCustomerEmail(customer.email());
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setIssuedAt(Instant.now());

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal gstTotal = BigDecimal.ZERO;
        for (OrderItem orderItem : order.getItems()) {
            ProductResponse product = productCatalogClient.getProduct(orderItem.getProductId(), authorizationHeader);
            InvoiceItem invoiceItem = toInvoiceItem(orderItem, product);
            subtotal = subtotal.add(invoiceItem.getTaxableAmount());
            gstTotal = gstTotal.add(invoiceItem.getGstAmount());
            invoice.addItem(invoiceItem);
        }

        invoice.setSubtotal(money(subtotal));
        invoice.setGstTotal(money(gstTotal));
        invoice.setTotalAmount(money(subtotal.add(gstTotal)));

        return invoiceMapper.toResponse(invoiceRepository.save(invoice));
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceResponse> getInvoices() {
        AuthenticatedUser currentUser = authenticatedUserService.currentUser();
        List<Invoice> invoices = authenticatedUserService.isAdmin(currentUser)
                ? invoiceRepository.findAllByOrderByCreatedAtDesc()
                : invoiceRepository.findByCustomerIdOrderByCreatedAtDesc(currentUser.id());
        return invoices.stream().map(invoiceMapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(Long invoiceId) {
        return invoiceMapper.toResponse(findInvoice(invoiceId));
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponse getInvoiceByNumber(String invoiceNumber) {
        Invoice invoice = invoiceRepository.findWithItemsByInvoiceNumberIgnoreCase(invoiceNumber)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceNumber));
        ensureCanView(invoice.getCustomerId());
        return invoiceMapper.toResponse(invoice);
    }

    @Override
    public InvoiceResponse updateStatus(Long invoiceId, InvoiceStatus status) {
        Invoice invoice = findInvoice(invoiceId);
        authenticatedUserService.requireAdmin();
        if (invoice.getStatus() == status) {
            return invoiceMapper.toResponse(invoice);
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(invoice.getStatus(), Set.of()).contains(status)) {
            throw new InvalidInvoiceStatusException(invoice.getStatus(), status);
        }
        invoice.setStatus(status);
        invoice.setPaidAt(status == InvoiceStatus.PAID ? Instant.now() : null);
        return invoiceMapper.toResponse(invoiceRepository.save(invoice));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] renderPdf(Long invoiceId) {
        return invoicePdfService.render(findInvoice(invoiceId));
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceDashboardResponse getDashboard() {
        AuthenticatedUser currentUser = authenticatedUserService.currentUser();
        List<Invoice> invoices = authenticatedUserService.isAdmin(currentUser)
                ? invoiceRepository.findAllByOrderByCreatedAtDesc()
                : invoiceRepository.findByCustomerIdOrderByCreatedAtDesc(currentUser.id());

        BigDecimal totalRevenue = sum(invoices, InvoiceStatus.ISSUED).add(sum(invoices, InvoiceStatus.PAID));
        BigDecimal paidRevenue = sum(invoices, InvoiceStatus.PAID);
        BigDecimal outstandingRevenue = sum(invoices, InvoiceStatus.ISSUED);
        BigDecimal gstCollected = invoices.stream()
                .filter(invoice -> invoice.getStatus() == InvoiceStatus.PAID)
                .map(Invoice::getGstTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new InvoiceDashboardResponse(
                invoices.size(),
                count(invoices, InvoiceStatus.ISSUED),
                count(invoices, InvoiceStatus.PAID),
                count(invoices, InvoiceStatus.CANCELLED),
                money(totalRevenue),
                money(paidRevenue),
                money(outstandingRevenue),
                money(gstCollected)
        );
    }

    private InvoiceItem toInvoiceItem(OrderItem orderItem, ProductResponse product) {
        BigDecimal taxableAmount = money(orderItem.getSubtotal());
        BigDecimal gstPercent = product.gstPercent() == null ? BigDecimal.ZERO : product.gstPercent();
        BigDecimal gstAmount = money(taxableAmount.multiply(gstPercent).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP));

        InvoiceItem item = new InvoiceItem();
        item.setProductId(product.id());
        item.setProductName(product.name());
        item.setSku(product.sku() == null || product.sku().isBlank() ? "SKU-" + product.id() : product.sku());
        item.setQuantity(orderItem.getQuantity());
        item.setUnitPrice(money(orderItem.getPrice()));
        item.setTaxableAmount(taxableAmount);
        item.setGstPercent(gstPercent);
        item.setGstAmount(gstAmount);
        item.setLineTotal(money(taxableAmount.add(gstAmount)));
        return item;
    }

    private Invoice findInvoice(Long invoiceId) {
        Invoice invoice = invoiceRepository.findWithItemsById(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));
        ensureCanView(invoice.getCustomerId());
        return invoice;
    }

    private void ensureCanView(Long customerId) {
        AuthenticatedUser currentUser = authenticatedUserService.currentUser();
        if (!authenticatedUserService.isAdmin(currentUser) && !customerId.equals(currentUser.id())) {
            throw new UnauthorizedOrderAccessException("You can only access your own invoices");
        }
    }

    private void ensureOrderCanBeInvoiced(SalesOrder order) {
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidOrderException("Cancelled orders cannot be invoiced");
        }
        if (order.getItems() == null || order.getItems().isEmpty()) {
            throw new InvalidOrderException("Order must contain at least one item before invoicing");
        }
    }

    private BigDecimal sum(List<Invoice> invoices, InvoiceStatus status) {
        return invoices.stream()
                .filter(invoice -> invoice.getStatus() == status)
                .map(Invoice::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private long count(List<Invoice> invoices, InvoiceStatus status) {
        return invoices.stream().filter(invoice -> invoice.getStatus() == status).count();
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
