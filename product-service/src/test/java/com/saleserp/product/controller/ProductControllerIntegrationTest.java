package com.saleserp.product.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.saleserp.product.dto.ApiResponse;
import com.saleserp.product.dto.ProductRequest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;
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
class ProductControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    void productsRequireAuthentication() {
        ResponseEntity<ApiResponse<Object>> response = restTemplate.exchange(
                url("/products"),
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
    void createAndFetchProductWithValidJwt() {
        ProductRequest request = new ProductRequest(
                "ERP Laptop",
                "ERP-LAP-100",
                "Procurement laptop",
                "Electronics",
                BigDecimal.valueOf(65000.00),
                12,
                BigDecimal.valueOf(18.00)
        );

        ResponseEntity<ApiResponse<Map<String, Object>>> createResponse = restTemplate.exchange(
                url("/products"),
                HttpMethod.POST,
                new HttpEntity<>(request, authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createResponse.getBody()).isNotNull();
        assertThat(createResponse.getBody().success()).isTrue();
        assertThat(createResponse.getBody().data()).containsEntry("sku", "ERP-LAP-100");

        ResponseEntity<ApiResponse<Map<String, Object>>> fetchResponse = restTemplate.exchange(
                url("/products/" + createResponse.getBody().data().get("id")),
                HttpMethod.GET,
                new HttpEntity<>(authHeaders()),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(fetchResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fetchResponse.getBody()).isNotNull();
        assertThat(fetchResponse.getBody().data()).containsEntry("name", "ERP Laptop");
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
