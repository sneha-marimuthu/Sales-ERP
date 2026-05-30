package com.saleserp.order.client;

import com.saleserp.order.exception.ProductUnavailableException;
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

@Component
public class RestProductCatalogClient implements ProductCatalogClient {

    private final RestTemplate restTemplate;
    private final String productServiceUrl;

    public RestProductCatalogClient(
            RestTemplate restTemplate,
            @Value("${app.services.product-url}") String productServiceUrl
    ) {
        this.restTemplate = restTemplate;
        this.productServiceUrl = productServiceUrl;
    }

    @Override
    public ProductResponse getProduct(Long productId, String authorizationHeader) {
        try {
            ResponseEntity<RemoteApiResponse<ProductResponse>> response = restTemplate.exchange(
                    productServiceUrl + "/products/" + productId,
                    HttpMethod.GET,
                    new HttpEntity<>(headers(authorizationHeader)),
                    new ParameterizedTypeReference<>() {
                    }
            );

            RemoteApiResponse<ProductResponse> body = response.getBody();
            if (body == null || !body.success() || body.data() == null) {
                throw new ProductUnavailableException(productId);
            }
            return body.data();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                throw new ProductUnavailableException(productId);
            }
            throw new RemoteServiceException("Product service rejected the request", ex);
        } catch (RestClientException ex) {
            throw new RemoteServiceException("Product service is unavailable", ex);
        }
    }

    private HttpHeaders headers(String authorizationHeader) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, authorizationHeader);
        return headers;
    }
}
