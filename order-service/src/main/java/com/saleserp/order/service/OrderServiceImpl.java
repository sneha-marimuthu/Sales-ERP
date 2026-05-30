package com.saleserp.order.service;

import com.saleserp.order.client.InventoryResponse;
import com.saleserp.order.client.InventoryServiceClient;
import com.saleserp.order.client.ProductCatalogClient;
import com.saleserp.order.client.ProductResponse;
import com.saleserp.order.dto.CreateOrderItemRequest;
import com.saleserp.order.dto.CreateOrderRequest;
import com.saleserp.order.dto.AuthenticatedUser;
import com.saleserp.order.dto.OrderResponse;
import com.saleserp.order.dto.OrderStatusHistoryResponse;
import com.saleserp.order.entity.OrderItem;
import com.saleserp.order.entity.OrderStatus;
import com.saleserp.order.entity.OrderStatusHistory;
import com.saleserp.order.entity.SalesOrder;
import com.saleserp.order.exception.InsufficientStockException;
import com.saleserp.order.exception.InvalidOrderException;
import com.saleserp.order.exception.InvalidOrderStatusException;
import com.saleserp.order.exception.OrderAlreadyCancelledException;
import com.saleserp.order.exception.OrderNotFoundException;
import com.saleserp.order.exception.UnauthorizedOrderAccessException;
import com.saleserp.order.mapper.OrderMapper;
import com.saleserp.order.repository.OrderRepository;
import com.saleserp.order.repository.OrderStatusHistoryRepository;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional
public class OrderServiceImpl implements OrderService {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(OrderStatus.PENDING, Set.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(OrderStatus.CONFIRMED, Set.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(OrderStatus.PROCESSING, Set.of(OrderStatus.SHIPPED));
        ALLOWED_TRANSITIONS.put(OrderStatus.SHIPPED, Set.of(OrderStatus.DELIVERED));
        ALLOWED_TRANSITIONS.put(OrderStatus.DELIVERED, Set.of());
        ALLOWED_TRANSITIONS.put(OrderStatus.CANCELLED, Set.of());
    }

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final ProductCatalogClient productCatalogClient;
    private final InventoryServiceClient inventoryServiceClient;
    private final AuthenticatedUserService authenticatedUserService;
    private final CustomerService customerService;
    private final OrderMapper orderMapper;
    private final String defaultWarehouse;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            OrderStatusHistoryRepository statusHistoryRepository,
            ProductCatalogClient productCatalogClient,
            InventoryServiceClient inventoryServiceClient,
            AuthenticatedUserService authenticatedUserService,
            CustomerService customerService,
            OrderMapper orderMapper,
            @Value("${app.inventory.default-warehouse}") String defaultWarehouse
    ) {
        this.orderRepository = orderRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.productCatalogClient = productCatalogClient;
        this.inventoryServiceClient = inventoryServiceClient;
        this.authenticatedUserService = authenticatedUserService;
        this.customerService = customerService;
        this.orderMapper = orderMapper;
        this.defaultWarehouse = normalizeWarehouse(defaultWarehouse);
    }

    @Override
    public OrderResponse createOrder(CreateOrderRequest request, String authorizationHeader) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new InvalidOrderException("Order must contain at least one item");
        }

        AuthenticatedUser actor = authenticatedUserService.currentUser();
        AuthenticatedUser customer = resolveOrderCustomer(request, actor);
        List<PreparedOrderItem> preparedItems = request.items()
                .stream()
                .map(item -> prepareItem(item, authorizationHeader))
                .toList();
        Map<InventoryKey, Integer> requestedByInventory = requestedQuantities(preparedItems);

        validateInventory(requestedByInventory, authorizationHeader);

        SalesOrder order = new SalesOrder();
        order.setUserId(customer.id());
        order.setPaymentMethod(request.paymentMethod());
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(calculateTotal(preparedItems));
        preparedItems.forEach(item -> order.addItem(toEntity(item)));

        SalesOrder saved = orderRepository.saveAndFlush(order);
        reserveInventory(saved, requestedByInventory, authorizationHeader);
        logStatusChange(saved, null, OrderStatus.PENDING, actor.email());

        return orderMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        AuthenticatedUser currentUser = authenticatedUserService.currentUser();
        List<SalesOrder> orders = authenticatedUserService.isAdmin(currentUser)
                ? orderRepository.findAllByOrderByCreatedAtDesc()
                : orderRepository.findByUserIdOrderByCreatedAtDesc(currentUser.id());
        return orders
                .stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long orderId) {
        SalesOrder order = findOrder(orderId);
        ensureCanView(order, authenticatedUserService.currentUser());
        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByUser(Long userId) {
        AuthenticatedUser currentUser = authenticatedUserService.currentUser();
        if (!authenticatedUserService.isAdmin(currentUser) && !currentUser.id().equals(userId)) {
            throw new UnauthorizedOrderAccessException("You can only access your own orders");
        }
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    @Override
    public OrderResponse updateStatus(Long orderId, OrderStatus status, String authorizationHeader) {
        AuthenticatedUser changedBy = authenticatedUserService.currentUser();
        SalesOrder order = findOrder(orderId);
        ensureCanChangeStatus(order, status, changedBy);
        if (order.getStatus() == status) {
            return orderMapper.toResponse(order);
        }
        OrderStatus previousStatus = order.getStatus();
        ensureTransitionAllowed(order, status);

        if (status == OrderStatus.CANCELLED) {
            releaseInventory(order, authorizationHeader);
        }

        order.setStatus(status);
        SalesOrder saved = orderRepository.save(order);
        logStatusChange(saved, previousStatus, status, changedBy.email());
        return orderMapper.toResponse(saved);
    }

    @Override
    public OrderResponse cancelOrder(Long orderId, String authorizationHeader) {
        return updateStatus(orderId, OrderStatus.CANCELLED, authorizationHeader);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> getOrderHistory(Long orderId) {
        ensureCanView(findOrder(orderId), authenticatedUserService.currentUser());
        return statusHistoryRepository.findByOrderIdOrderByChangedAtAsc(orderId)
                .stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    private PreparedOrderItem prepareItem(CreateOrderItemRequest item, String authorizationHeader) {
        ProductResponse product = productCatalogClient.getProduct(item.productId(), authorizationHeader);
        String warehouse = resolveWarehouse(item.warehouse());
        BigDecimal subtotal = product.price().multiply(BigDecimal.valueOf(item.quantity()));
        return new PreparedOrderItem(product.id(), item.quantity(), product.price(), subtotal, warehouse);
    }

    private AuthenticatedUser resolveOrderCustomer(CreateOrderRequest request, AuthenticatedUser actor) {
        if (authenticatedUserService.isAdmin(actor) && request.userId() != null) {
            return customerService.getCustomer(request.userId());
        }
        return actor;
    }

    private void ensureCanView(SalesOrder order, AuthenticatedUser user) {
        if (!authenticatedUserService.isAdmin(user) && !order.getUserId().equals(user.id())) {
            throw new UnauthorizedOrderAccessException("You can only access your own orders");
        }
    }

    private void ensureCanChangeStatus(SalesOrder order, OrderStatus requestedStatus, AuthenticatedUser user) {
        if (authenticatedUserService.isAdmin(user)) {
            return;
        }
        if (!order.getUserId().equals(user.id())) {
            throw new UnauthorizedOrderAccessException("You can only modify your own orders");
        }
        if (requestedStatus != OrderStatus.CANCELLED || order.getStatus() != OrderStatus.PENDING) {
            throw new UnauthorizedOrderAccessException("Customers can only cancel their own pending orders");
        }
    }

    private Map<InventoryKey, Integer> requestedQuantities(List<PreparedOrderItem> preparedItems) {
        return preparedItems.stream()
                .collect(Collectors.groupingBy(
                        item -> new InventoryKey(item.productId(), item.warehouse()),
                        Collectors.summingInt(PreparedOrderItem::quantity)
                ));
    }

    private void validateInventory(Map<InventoryKey, Integer> requestedByInventory, String authorizationHeader) {
        requestedByInventory.forEach((key, requestedQuantity) -> {
            InventoryResponse inventory = inventoryServiceClient.getInventory(
                    key.productId(),
                    key.warehouse(),
                    authorizationHeader
            );
            int availableQuantity = inventory.availableQuantity() == null ? 0 : inventory.availableQuantity();
            if (availableQuantity < requestedQuantity) {
                throw new InsufficientStockException(
                        key.productId(),
                        key.warehouse(),
                        availableQuantity,
                        requestedQuantity
                );
            }
        });
    }

    private void reserveInventory(
            SalesOrder order,
            Map<InventoryKey, Integer> requestedByInventory,
            String authorizationHeader
    ) {
        String reference = "ORDER-" + order.getId();
        requestedByInventory.forEach((key, quantity) -> inventoryServiceClient.reserveStock(
                key.productId(),
                key.warehouse(),
                quantity,
                reference,
                authorizationHeader
        ));
    }

    private void releaseInventory(SalesOrder order, String authorizationHeader) {
        Map<InventoryKey, Integer> quantityByInventory = order.getItems()
                .stream()
                .collect(Collectors.groupingBy(
                        item -> new InventoryKey(item.getProductId(), item.getWarehouse()),
                        Collectors.summingInt(OrderItem::getQuantity)
                ));
        String reference = "ORDER-CANCEL-" + order.getId();
        quantityByInventory.forEach((key, quantity) -> inventoryServiceClient.releaseStock(
                key.productId(),
                key.warehouse(),
                quantity,
                reference,
                authorizationHeader
        ));
    }

    private SalesOrder findOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    private void ensureTransitionAllowed(SalesOrder order, OrderStatus requestedStatus) {
        OrderStatus currentStatus = order.getStatus();
        if (currentStatus == OrderStatus.CANCELLED) {
            throw new OrderAlreadyCancelledException(order.getId());
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(requestedStatus)) {
            throw new InvalidOrderStatusException(currentStatus, requestedStatus);
        }
    }

    private void logStatusChange(
            SalesOrder order,
            OrderStatus previousStatus,
            OrderStatus newStatus,
            String changedBy
    ) {
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);
        statusHistoryRepository.save(history);
    }

    private BigDecimal calculateTotal(List<PreparedOrderItem> preparedItems) {
        return preparedItems.stream()
                .map(PreparedOrderItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private OrderItem toEntity(PreparedOrderItem preparedItem) {
        OrderItem item = new OrderItem();
        item.setProductId(preparedItem.productId());
        item.setQuantity(preparedItem.quantity());
        item.setPrice(preparedItem.price());
        item.setSubtotal(preparedItem.subtotal());
        item.setWarehouse(preparedItem.warehouse());
        return item;
    }

    private String resolveWarehouse(String warehouse) {
        return StringUtils.hasText(warehouse) ? normalizeWarehouse(warehouse) : defaultWarehouse;
    }

    private String normalizeWarehouse(String warehouse) {
        return warehouse == null ? null : warehouse.trim().toUpperCase();
    }

    private record PreparedOrderItem(
            Long productId,
            Integer quantity,
            BigDecimal price,
            BigDecimal subtotal,
            String warehouse
    ) {
    }

    private record InventoryKey(
            Long productId,
            String warehouse
    ) {
    }
}
