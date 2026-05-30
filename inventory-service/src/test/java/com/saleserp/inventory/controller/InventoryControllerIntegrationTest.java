package com.saleserp.inventory.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.saleserp.inventory.dto.ApiResponse;
import com.saleserp.inventory.dto.StockUpdateRequest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class InventoryControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    void inventoryRequiresAuthentication() {
        ResponseEntity<ApiResponse<Object>> response = restTemplate.exchange(
                url("/inventory/product/1"),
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
    void addReduceFetchAndHistoryWithValidJwt() {
        ResponseEntity<ApiResponse<Map<String, Object>>> addResponse = restTemplate.exchange(
                url("/inventory/add"),
                HttpMethod.POST,
                new HttpEntity<>(new StockUpdateRequest(101L, "main", 20, "GRN-101"), authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(addResponse.getBody()).isNotNull();
        assertThat(addResponse.getBody().data()).containsEntry("quantity", 20);

        ResponseEntity<ApiResponse<Map<String, Object>>> reduceResponse = restTemplate.exchange(
                url("/inventory/reduce"),
                HttpMethod.POST,
                new HttpEntity<>(new StockUpdateRequest(101L, "main", 7, "ORDER-101"), authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(reduceResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reduceResponse.getBody()).isNotNull();
        assertThat(reduceResponse.getBody().data()).containsEntry("availableQuantity", 13);

        ResponseEntity<ApiResponse<Map<String, Object>>> fetchResponse = restTemplate.exchange(
                url("/inventory/product/101?warehouse=main"),
                HttpMethod.GET,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(fetchResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fetchResponse.getBody()).isNotNull();
        assertThat(fetchResponse.getBody().data()).containsEntry("warehouse", "MAIN");

        ResponseEntity<ApiResponse<List<Map<String, Object>>>> historyResponse = restTemplate.exchange(
                url("/inventory/history/101"),
                HttpMethod.GET,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(historyResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(historyResponse.getBody()).isNotNull();
        assertThat(historyResponse.getBody().data()).hasSize(2);
    }

    @Test
    void reduceRejectsNegativeInventory() {
        ResponseEntity<ApiResponse<Object>> response = restTemplate.exchange(
                url("/inventory/reduce"),
                HttpMethod.POST,
                new HttpEntity<>(new StockUpdateRequest(909L, "main", 1, "ORDER-909"), authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().success()).isFalse();
    }

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(validToken());
        return headers;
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
}