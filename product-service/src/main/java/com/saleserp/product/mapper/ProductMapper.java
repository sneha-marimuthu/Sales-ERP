package com.saleserp.product.mapper;

import com.saleserp.product.dto.ProductRequest;
import com.saleserp.product.dto.ProductResponse;
import com.saleserp.product.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    public Product toEntity(ProductRequest request) {
        Product product = new Product();
        updateEntity(product, request);
        return product;
    }

    public void updateEntity(Product product, ProductRequest request) {
        product.setName(trim(request.name()));
        product.setSku(trim(request.sku()));
        product.setDescription(trim(request.description()));
        product.setCategory(trim(request.category()));
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setGstPercent(request.gstPercent());
    }

    public ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                product.getDescription(),
                product.getCategory(),
                product.getPrice(),
                product.getStockQuantity(),
                product.getGstPercent(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
