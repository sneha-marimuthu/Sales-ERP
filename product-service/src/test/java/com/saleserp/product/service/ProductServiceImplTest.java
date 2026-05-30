package com.saleserp.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.saleserp.product.dto.ProductRequest;
import com.saleserp.product.dto.ProductResponse;
import com.saleserp.product.entity.Product;
import com.saleserp.product.exception.DuplicateSkuException;
import com.saleserp.product.exception.ProductNotFoundException;
import com.saleserp.product.mapper.ProductMapper;
import com.saleserp.product.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    private ProductServiceImpl productService;

    @BeforeEach
    void setUp() {
        productService = new ProductServiceImpl(productRepository, new ProductMapper());
    }

    @Test
    void createPersistsProductWhenSkuIsUnique() {
        ProductRequest request = request("Laptop", "lap-001");
        Product saved = product(1L, "Laptop", "LAP-001");
        when(productRepository.existsBySkuIgnoreCase("lap-001")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenReturn(saved);

        ProductResponse response = productService.create(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.sku()).isEqualTo("LAP-001");
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void createRejectsDuplicateSku() {
        ProductRequest request = request("Laptop", "LAP-001");
        when(productRepository.existsBySkuIgnoreCase("LAP-001")).thenReturn(true);

        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOf(DuplicateSkuException.class)
                .hasMessageContaining("LAP-001");

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void updateRejectsMissingProduct() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(99L, request("Mouse", "MOU-001")))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void searchReturnsAllProductsWhenKeywordIsBlank() {
        when(productRepository.findAll()).thenReturn(List.of(product(1L, "Laptop", "LAP-001")));

        List<ProductResponse> responses = productService.search(" ");

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).name()).isEqualTo("Laptop");
    }

    private ProductRequest request(String name, String sku) {
        return new ProductRequest(
                name,
                sku,
                "Business grade device",
                "Electronics",
                BigDecimal.valueOf(49999.99),
                25,
                BigDecimal.valueOf(18.00)
        );
    }

    private Product product(Long id, String name, String sku) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setSku(sku);
        product.setDescription("Business grade device");
        product.setCategory("Electronics");
        product.setPrice(BigDecimal.valueOf(49999.99));
        product.setStockQuantity(25);
        product.setGstPercent(BigDecimal.valueOf(18.00));
        product.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        product.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return product;
    }
}
