package com.saleserp.order.client;

public interface ProductCatalogClient {

    ProductResponse getProduct(Long productId, String authorizationHeader);
}
