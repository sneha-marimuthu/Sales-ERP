package com.saleserp.order.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.saleserp.order.client.InventoryResponse;
import com.saleserp.order.client.InventoryServiceClient;
import com.saleserp.order.client.ProductCatalogClient;
import com.saleserp.order.client.ProductResponse;
import com.saleserp.order.dto.ApiResponse;
import com.saleserp.order.dto.CreateOrderItemRequest;
import com.saleserp.order.dto.CreateOrderRequest;
import com.saleserp.order.dto.UpdateOrderStatusRequest;
import com.saleserp.order.entity.OrderStatus;
import com.saleserp.order.entity.PaymentMethod;
import com.saleserp.order.exception.InsufficientStockException;
import com.saleserp.order.exception.ProductUnavailableException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class OrderControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private FakeProductCatalogClient productCatalogClient;

    @Autowired
    private FakeInventoryServiceClient inventoryServiceClient;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void setUp() {
        productCatalogClient.reset();
        inventoryServiceClient.reset();
    }

    @Test
    void ordersRequireAuthentication() {
        ResponseEntity<ApiResponse<Object>> response = restTemplate.exchange(
                url("/orders"),
                HttpMethod.GET,
                HttpEntity.EMPTY,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().success()).isFalse();
    }

    @Test
    void createFetchConfirmAndCancelOrderWithValidJwt() {
        productCatalogClient.addProduct(101L, "50.00");
        inventoryServiceClient.setAvailable(101L, "MAIN", 10);
        CreateOrderRequest request = new CreateOrderRequest(
                8L,
                PaymentMethod.CASH_ON_DELIVERY,
                List.of(new CreateOrderItemRequest(101L, 3, null))
        );

        ResponseEntity<ApiResponse<Map<String, Object>>> createResponse = restTemplate.exchange(
                url("/orders"),
                HttpMethod.POST,
                new HttpEntity<>(request, authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createResponse.getBody()).isNotNull();
        assertThat(createResponse.getBody().success()).isTrue();
        assertThat(createResponse.getBody().data()).containsEntry("totalAmount", 150.0);
        assertThat(createResponse.getBody().data()).containsEntry("paymentMethod", "CASH_ON_DELIVERY");
        assertThat(createResponse.getBody().data()).containsEntry("paymentStatus", "PENDING");
        assertThat(inventoryServiceClient.available(101L, "MAIN")).isEqualTo(7);
        Number orderId = (Number) createResponse.getBody().data().get("id");

        ResponseEntity<ApiResponse<Map<String, Object>>> fetchResponse = restTemplate.exchange(
                url("/orders/" + orderId.longValue()),
                HttpMethod.GET,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(fetchResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fetchResponse.getBody()).isNotNull();
        assertThat(fetchResponse.getBody().data()).containsEntry("userId", 8);

        ResponseEntity<ApiResponse<Map<String, Object>>> confirmResponse = restTemplate.exchange(
                url("/orders/" + orderId.longValue() + "/status"),
                HttpMethod.PUT,
                new HttpEntity<>(new UpdateOrderStatusRequest(OrderStatus.CONFIRMED), authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(confirmResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(confirmResponse.getBody()).isNotNull();
        assertThat(confirmResponse.getBody().data()).containsEntry("status", "CONFIRMED");

        ResponseEntity<ApiResponse<Map<String, Object>>> cancelResponse = restTemplate.exchange(
                url("/orders/" + orderId.longValue() + "/cancel"),
                HttpMethod.PUT,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(cancelResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cancelResponse.getBody()).isNotNull();
        assertThat(cancelResponse.getBody().data()).containsEntry("status", "CANCELLED");
        assertThat(inventoryServiceClient.available(101L, "MAIN")).isEqualTo(10);

        ResponseEntity<ApiResponse<List<Map<String, Object>>>> historyResponse = restTemplate.exchange(
                url("/orders/" + orderId.longValue() + "/history"),
                HttpMethod.GET,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(historyResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(historyResponse.getBody()).isNotNull();
        assertThat(historyResponse.getBody().data())
                .extracting(entry -> entry.get("newStatus"))
                .containsExactly("PENDING", "CONFIRMED", "CANCELLED");
    }

    @Test
    void createOrderRejectsInsufficientStock() {
        productCatalogClient.addProduct(202L, "99.00");
        inventoryServiceClient.setAvailable(202L, "MAIN", 1);
        CreateOrderRequest request = new CreateOrderRequest(
                8L,
                PaymentMethod.CASH_ON_DELIVERY,
                List.of(new CreateOrderItemRequest(202L, 2, null))
        );

        ResponseEntity<ApiResponse<Object>> response = restTemplate.exchange(
                url("/orders"),
                HttpMethod.POST,
                new HttpEntity<>(request, authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().success()).isFalse();
    }

    @Test
    void updateStatusAcceptsLowercaseEnumValues() {
        Long orderId = createPendingOrder(303L);

        ResponseEntity<ApiResponse<Map<String, Object>>> response = restTemplate.exchange(
                url("/orders/" + orderId + "/status"),
                HttpMethod.PUT,
                new HttpEntity<>("{\"status\":\"confirmed\"}", jsonAuthHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().data()).containsEntry("status", "CONFIRMED");
    }

    @Test
    void updateStatusRejectsUnknownEnumValuesAsBadRequest() {
        Long orderId = createPendingOrder(404L);

        ResponseEntity<ApiResponse<Object>> response = restTemplate.exchange(
                url("/orders/" + orderId + "/status"),
                HttpMethod.PUT,
                new HttpEntity<>("{\"status\":\"packed\"}", jsonAuthHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().success()).isFalse();
    }

    @Test
    void statusWorkflowSupportsProcessingShippedDeliveredAndLocksDeliveredOrders() {
        Long orderId = createPendingOrder(505L);

        updateStatus(orderId, OrderStatus.CONFIRMED, HttpStatus.OK);
        updateStatus(orderId, OrderStatus.PROCESSING, HttpStatus.OK);
        updateStatus(orderId, OrderStatus.SHIPPED, HttpStatus.OK);
        ResponseEntity<ApiResponse<Map<String, Object>>> deliveredResponse = updateStatus(
                orderId,
                OrderStatus.DELIVERED,
                HttpStatus.OK
        );
        assertThat(deliveredResponse.getBody()).isNotNull();
        assertThat(deliveredResponse.getBody().data()).containsEntry("status", "DELIVERED");

        ResponseEntity<ApiResponse<Map<String, Object>>> cancelResponse = restTemplate.exchange(
                url("/orders/" + orderId + "/cancel"),
                HttpMethod.PUT,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(cancelResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void invalidTransitionIsRejected() {
        Long orderId = createPendingOrder(606L);
        updateStatus(orderId, OrderStatus.CONFIRMED, HttpStatus.OK);

        ResponseEntity<ApiResponse<Map<String, Object>>> response = updateStatus(
                orderId,
                OrderStatus.SHIPPED,
                HttpStatus.BAD_REQUEST
        );

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().success()).isFalse();
    }

    @Test
    void generateInvoiceMarksPaidAndDownloadsPdf() {
        Long orderId = createPendingOrder(707L);

        ResponseEntity<ApiResponse<Map<String, Object>>> createInvoiceResponse = restTemplate.exchange(
                url("/invoices/orders/" + orderId),
                HttpMethod.POST,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(createInvoiceResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createInvoiceResponse.getBody()).isNotNull();
        Map<String, Object> invoice = createInvoiceResponse.getBody().data();
        assertThat(invoice.get("invoiceNumber")).asString().startsWith("INV-");
        assertThat(invoice).containsEntry("status", "ISSUED");
        assertThat(invoice).containsEntry("subtotal", 10.0);
        assertThat(invoice).containsEntry("gstTotal", 1.8);
        assertThat(invoice).containsEntry("totalAmount", 11.8);
        Number invoiceId = (Number) invoice.get("id");

        ResponseEntity<ApiResponse<Map<String, Object>>> paidResponse = restTemplate.exchange(
                url("/invoices/" + invoiceId.longValue() + "/status"),
                HttpMethod.PUT,
                new HttpEntity<>("{\"status\":\"paid\"}", jsonAuthHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(paidResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(paidResponse.getBody()).isNotNull();
        assertThat(paidResponse.getBody().data()).containsEntry("status", "PAID");

        ResponseEntity<byte[]> pdfResponse = restTemplate.exchange(
                url("/invoices/" + invoiceId.longValue() + "/pdf"),
                HttpMethod.GET,
                new HttpEntity<>(authHeaders()),
                byte[].class
        );

        assertThat(pdfResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(pdfResponse.getHeaders().getContentType()).isNotNull();
        assertThat(pdfResponse.getHeaders().getContentType().toString()).isEqualTo("application/pdf");
        assertThat(pdfResponse.getBody()).isNotEmpty();

        ResponseEntity<ApiResponse<Map<String, Object>>> dashboardResponse = restTemplate.exchange(
                url("/invoices/dashboard"),
                HttpMethod.GET,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(dashboardResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(dashboardResponse.getBody()).isNotNull();
        assertThat(((Number) dashboardResponse.getBody().data().get("paidRevenue")).doubleValue()).isGreaterThanOrEqualTo(11.8);
    }

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(validToken());
        return headers;
    }

    private HttpHeaders jsonAuthHeaders() {
        HttpHeaders headers = authHeaders();
        headers.set(HttpHeaders.CONTENT_TYPE, "application/json");
        return headers;
    }

    private Long createPendingOrder(Long productId) {
        productCatalogClient.addProduct(productId, "10.00");
        inventoryServiceClient.setAvailable(productId, "MAIN", 5);
        CreateOrderRequest request = new CreateOrderRequest(
                8L,
                PaymentMethod.CASH_ON_DELIVERY,
                List.of(new CreateOrderItemRequest(productId, 1, null))
        );

        ResponseEntity<ApiResponse<Map<String, Object>>> createResponse = restTemplate.exchange(
                url("/orders"),
                HttpMethod.POST,
                new HttpEntity<>(request, authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createResponse.getBody()).isNotNull();
        return ((Number) createResponse.getBody().data().get("id")).longValue();
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateStatus(
            Long orderId,
            OrderStatus status,
            HttpStatus expectedStatus
    ) {
        ResponseEntity<ApiResponse<Map<String, Object>>> response = restTemplate.exchange(
                url("/orders/" + orderId + "/status"),
                HttpMethod.PUT,
                new HttpEntity<>(new UpdateOrderStatusRequest(status), authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(response.getStatusCode()).isEqualTo(expectedStatus);
        return response;
    }

    private String validToken() {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject("admin@example.com")
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(900)))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret)), SignatureAlgorithm.HS256)
                .compact();
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    @TestConfiguration
    static class TestClientsConfig {

        @Bean
        @Primary
        FakeProductCatalogClient fakeProductCatalogClient() {
            return new FakeProductCatalogClient();
        }

        @Bean
        @Primary
        FakeInventoryServiceClient fakeInventoryServiceClient() {
            return new FakeInventoryServiceClient();
        }
    }

    static class FakeProductCatalogClient implements ProductCatalogClient {

        private final Map<Long, ProductResponse> products = new ConcurrentHashMap<>();

        void reset() {
            products.clear();
        }

        void addProduct(Long productId, String price) {
            products.put(productId, new ProductResponse(
                    productId,
                    "Product " + productId,
                    "SKU-" + productId,
                    null,
                    "General",
                    new BigDecimal(price),
                    100,
                    BigDecimal.valueOf(18),
                    Instant.parse("2026-01-01T00:00:00Z"),
                    Instant.parse("2026-01-01T00:00:00Z")
            ));
        }

        @Override
        public ProductResponse getProduct(Long productId, String authorizationHeader) {
            ProductResponse product = products.get(productId);
            if (product == null) {
                throw new ProductUnavailableException(productId);
            }
            return product;
        }
    }

    static class FakeInventoryServiceClient implements InventoryServiceClient {

        private final Map<String, Integer> availableByProductAndWarehouse = new ConcurrentHashMap<>();

        void reset() {
            availableByProductAndWarehouse.clear();
        }

        void setAvailable(Long productId, String warehouse, int availableQuantity) {
            availableByProductAndWarehouse.put(key(productId, warehouse), availableQuantity);
        }

        int available(Long productId, String warehouse) {
            return availableByProductAndWarehouse.getOrDefault(key(productId, warehouse), 0);
        }

        @Override
        public InventoryResponse getInventory(Long productId, String warehouse, String authorizationHeader) {
            return response(productId, warehouse, available(productId, warehouse));
        }

        @Override
        public InventoryResponse reserveStock(
                Long productId,
                String warehouse,
                Integer quantity,
                String reference,
                String authorizationHeader
        ) {
            int availableQuantity = available(productId, warehouse);
            if (availableQuantity < quantity) {
                throw new InsufficientStockException(productId, warehouse, availableQuantity, quantity);
            }
            setAvailable(productId, warehouse, availableQuantity - quantity);
            return response(productId, warehouse, availableQuantity - quantity);
        }

        @Override
        public InventoryResponse releaseStock(
                Long productId,
                String warehouse,
                Integer quantity,
                String reference,
                String authorizationHeader
        ) {
            int availableQuantity = available(productId, warehouse) + quantity;
            setAvailable(productId, warehouse, availableQuantity);
            return response(productId, warehouse, availableQuantity);
        }

        private InventoryResponse response(Long productId, String warehouse, int availableQuantity) {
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

        private String key(Long productId, String warehouse) {
            return productId + ":" + warehouse.toUpperCase();
        }
    }
}
