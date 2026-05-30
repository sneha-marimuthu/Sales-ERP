package com.saleserp.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.saleserp.order.client.InventoryResponse;
import com.saleserp.order.client.InventoryServiceClient;
import com.saleserp.order.client.ProductCatalogClient;
import com.saleserp.order.client.ProductResponse;
import com.saleserp.order.dto.AuthenticatedUser;
import com.saleserp.order.dto.CreateOrderItemRequest;
import com.saleserp.order.dto.CreateOrderRequest;
import com.saleserp.order.dto.OrderResponse;
import com.saleserp.order.entity.OrderStatusHistory;
import com.saleserp.order.entity.OrderStatus;
import com.saleserp.order.entity.PaymentMethod;
import com.saleserp.order.entity.SalesOrder;
import com.saleserp.order.exception.InsufficientStockException;
import com.saleserp.order.exception.InvalidOrderStatusException;
import com.saleserp.order.mapper.OrderMapper;
import com.saleserp.order.repository.OrderRepository;
import com.saleserp.order.repository.OrderStatusHistoryRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    private static final String AUTH = "Bearer token";

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderStatusHistoryRepository statusHistoryRepository;

    @Mock
    private ProductCatalogClient productCatalogClient;

    @Mock
    private InventoryServiceClient inventoryServiceClient;

    @Mock
    private AuthenticatedUserService authenticatedUserService;

    @Mock
    private CustomerService customerService;

    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        when(authenticatedUserService.currentUser()).thenReturn(user());
        when(authenticatedUserService.isAdmin(ArgumentMatchers.any(AuthenticatedUser.class))).thenReturn(true);
        orderService = new OrderServiceImpl(
                orderRepository,
                statusHistoryRepository,
                productCatalogClient,
                inventoryServiceClient,
                authenticatedUserService,
                customerService,
                new OrderMapper(),
                "MAIN"
        );
    }

    @Test
    void createOrderCalculatesTotalAndReservesStock() {
        CreateOrderRequest request = new CreateOrderRequest(8L, PaymentMethod.CASH_ON_DELIVERY, List.of(
                new CreateOrderItemRequest(101L, 2, null),
                new CreateOrderItemRequest(102L, 1, "secondary")
        ));
        when(customerService.getCustomer(8L)).thenReturn(customer());
        when(productCatalogClient.getProduct(101L, AUTH)).thenReturn(product(101L, "100.00"));
        when(productCatalogClient.getProduct(102L, AUTH)).thenReturn(product(102L, "25.50"));
        when(inventoryServiceClient.getInventory(101L, "MAIN", AUTH)).thenReturn(inventory(101L, "MAIN", 5));
        when(inventoryServiceClient.getInventory(102L, "SECONDARY", AUTH)).thenReturn(inventory(102L, "SECONDARY", 2));
        when(orderRepository.saveAndFlush(any(SalesOrder.class))).thenAnswer(invocation -> {
            SalesOrder order = invocation.getArgument(0);
            order.setId(55L);
            order.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
            order.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
            return order;
        });

        OrderResponse response = orderService.createOrder(request, AUTH);

        assertThat(response.id()).isEqualTo(55L);
        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.totalAmount()).isEqualByComparingTo("225.50");
        verify(inventoryServiceClient).reserveStock(101L, "MAIN", 2, "ORDER-55", AUTH);
        verify(inventoryServiceClient).reserveStock(102L, "SECONDARY", 1, "ORDER-55", AUTH);
        verify(statusHistoryRepository).save(any(OrderStatusHistory.class));
    }

    @Test
    void createOrderRejectsInsufficientAggregateStock() {
        CreateOrderRequest request = new CreateOrderRequest(8L, PaymentMethod.CASH_ON_DELIVERY, List.of(
                new CreateOrderItemRequest(101L, 2, null),
                new CreateOrderItemRequest(101L, 2, null)
        ));
        when(customerService.getCustomer(8L)).thenReturn(customer());
        when(productCatalogClient.getProduct(101L, AUTH)).thenReturn(product(101L, "10.00"));
        when(inventoryServiceClient.getInventory(101L, "MAIN", AUTH)).thenReturn(inventory(101L, "MAIN", 3));

        assertThatThrownBy(() -> orderService.createOrder(request, AUTH))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Available: 3, requested: 4");
    }

    @Test
    void cancellingConfirmedOrderReleasesStock() {
        SalesOrder order = savedOrder(OrderStatus.CONFIRMED);
        when(orderRepository.findById(55L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);

        OrderResponse response = orderService.cancelOrder(55L, AUTH);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(inventoryServiceClient).releaseStock(101L, "MAIN", 2, "ORDER-CANCEL-55", AUTH);
    }

    @Test
    void deliveredOrderCannotBeCancelled() {
        when(orderRepository.findById(55L)).thenReturn(Optional.of(savedOrder(OrderStatus.DELIVERED)));

        assertThatThrownBy(() -> orderService.cancelOrder(55L, AUTH))
                .isInstanceOf(InvalidOrderStatusException.class)
                .hasMessageContaining("DELIVERED to CANCELLED");
    }

    @Test
    void confirmedOrderCanMoveToProcessing() {
        SalesOrder order = savedOrder(OrderStatus.CONFIRMED);
        when(orderRepository.findById(55L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);

        OrderResponse response = orderService.updateStatus(55L, OrderStatus.PROCESSING, AUTH);

        assertThat(response.status()).isEqualTo(OrderStatus.PROCESSING);
        verify(statusHistoryRepository).save(any(OrderStatusHistory.class));
    }

    @Test
    void createOrderPersistsOrderItems() {
        CreateOrderRequest request = new CreateOrderRequest(8L, PaymentMethod.UPI, List.of(new CreateOrderItemRequest(101L, 3, null)));
        when(customerService.getCustomer(8L)).thenReturn(customer());
        when(productCatalogClient.getProduct(101L, AUTH)).thenReturn(product(101L, "15.00"));
        when(inventoryServiceClient.getInventory(101L, "MAIN", AUTH)).thenReturn(inventory(101L, "MAIN", 4));
        when(orderRepository.saveAndFlush(any(SalesOrder.class))).thenAnswer(invocation -> {
            SalesOrder order = invocation.getArgument(0);
            order.setId(90L);
            return order;
        });

        orderService.createOrder(request, AUTH);

        ArgumentCaptor<SalesOrder> captor = ArgumentCaptor.forClass(SalesOrder.class);
        verify(orderRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getItems()).hasSize(1);
        assertThat(captor.getValue().getItems().get(0).getSubtotal()).isEqualByComparingTo("45.00");
        assertThat(captor.getValue().getUserId()).isEqualTo(8L);
        assertThat(captor.getValue().getPaymentMethod()).isEqualTo(PaymentMethod.UPI);
    }

    private ProductResponse product(Long productId, String price) {
        return new ProductResponse(
                productId,
                "Product " + productId,
                "SKU-" + productId,
                null,
                "General",
                new BigDecimal(price),
                10,
                BigDecimal.valueOf(18),
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z")
        );
    }

    private InventoryResponse inventory(Long productId, String warehouse, int availableQuantity) {
        return new InventoryResponse(
                1L,
                productId,
                warehouse,
                availableQuantity,
                0,
                availableQuantity,
                availableQuantity,
                0,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z")
        );
    }

    private SalesOrder savedOrder(OrderStatus status) {
        SalesOrder order = new SalesOrder();
        order.setId(55L);
        order.setUserId(7L);
        order.setStatus(status);
        order.setTotalAmount(BigDecimal.valueOf(30));
        order.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        order.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));

        com.saleserp.order.entity.OrderItem item = new com.saleserp.order.entity.OrderItem();
        item.setProductId(101L);
        item.setQuantity(2);
        item.setPrice(BigDecimal.valueOf(15));
        item.setSubtotal(BigDecimal.valueOf(30));
        item.setWarehouse("MAIN");
        order.addItem(item);
        return order;
    }

    private AuthenticatedUser user() {
        return new AuthenticatedUser(7L, "admin@example.com", "Admin", "ADMIN");
    }

    private AuthenticatedUser customer() {
        return new AuthenticatedUser(8L, "customer@example.com", "Customer", "CUSTOMER");
    }
}
