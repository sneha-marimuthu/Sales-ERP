package com.saleserp.order.client;

import com.saleserp.order.exception.InsufficientStockException;
import com.saleserp.order.exception.RemoteServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class RestInventoryServiceClient implements InventoryServiceClient {

    private final RestTemplate restTemplate;
    private final String inventoryServiceUrl;

    public RestInventoryServiceClient(
            RestTemplate restTemplate,
            @Value("${app.services.inventory-url}") String inventoryServiceUrl
    ) {
        this.restTemplate = restTemplate;
        this.inventoryServiceUrl = inventoryServiceUrl;
    }

    @Override
    public InventoryResponse getInventory(Long productId, String warehouse, String authorizationHeader) {
        String url = UriComponentsBuilder
                .fromUriString(inventoryServiceUrl + "/inventory/product/" + productId)
                .queryParam("warehouse", warehouse)
                .toUriString();
        return exchangeInventory(url, HttpMethod.GET, null, authorizationHeader, productId, warehouse, 0);
    }

    @Override
    public InventoryResponse reserveStock(
            Long productId,
            String warehouse,
            Integer quantity,
            String reference,
            String authorizationHeader
    ) {
        return exchangeInventory(
                inventoryServiceUrl + "/inventory/reduce",
                HttpMethod.POST,
                new StockUpdateRequest(productId, warehouse, quantity, reference),
                authorizationHeader,
                productId,
                warehouse,
                quantity
        );
    }

    @Override
    public InventoryResponse releaseStock(
            Long productId,
            String warehouse,
            Integer quantity,
            String reference,
            String authorizationHeader
    ) {
        return exchangeInventory(
                inventoryServiceUrl + "/inventory/add",
                HttpMethod.POST,
                new StockUpdateRequest(productId, warehouse, quantity, reference),
                authorizationHeader,
                productId,
                warehouse,
                quantity
        );
    }

    private InventoryResponse exchangeInventory(
            String url,
            HttpMethod method,
            StockUpdateRequest payload,
            String authorizationHeader,
            Long productId,
            String warehouse,
            int requestedQuantity
    ) {
        try {
            ResponseEntity<RemoteApiResponse<InventoryResponse>> response = restTemplate.exchange(
                    url,
                    method,
                    new HttpEntity<>(payload, headers(authorizationHeader)),
                    new ParameterizedTypeReference<>() {
                    }
            );

            RemoteApiResponse<InventoryResponse> body = response.getBody();
            if (body == null || !body.success() || body.data() == null) {
                throw new RemoteServiceException("Inventory service returned an empty response");
            }
            return body.data();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                throw new InsufficientStockException(productId, warehouse, 0, requestedQuantity);
            }
            throw new RemoteServiceException("Inventory service rejected the request", ex);
        } catch (RestClientException ex) {
            throw new RemoteServiceException("Inventory service is unavailable", ex);
        }
    }

    private HttpHeaders headers(String authorizationHeader) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, authorizationHeader);
        return headers;
    }
}
