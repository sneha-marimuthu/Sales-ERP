package com.saleserp.product.service;

import com.saleserp.product.dto.ProductRequest;
import com.saleserp.product.dto.ProductResponse;
import com.saleserp.product.entity.Product;
import com.saleserp.product.exception.DuplicateSkuException;
import com.saleserp.product.exception.ProductNotFoundException;
import com.saleserp.product.mapper.ProductMapper;
import com.saleserp.product.repository.ProductRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;

    public ProductServiceImpl(ProductRepository productRepository, ProductMapper productMapper) {
        this.productRepository = productRepository;
        this.productMapper = productMapper;
    }

    @Override
    public ProductResponse create(ProductRequest request) {
        ensureSkuIsAvailable(request.sku(), null);
        Product product = productMapper.toEntity(request);
        return productMapper.toResponse(productRepository.save(product));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getAll() {
        return productRepository.findAll()
                .stream()
                .map(productMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        return productMapper.toResponse(findProduct(id));
    }

    @Override
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findProduct(id);
        ensureSkuIsAvailable(request.sku(), id);
        productMapper.updateEntity(product, request);
        return productMapper.toResponse(productRepository.save(product));
    }

    @Override
    public void delete(Long id) {
        Product product = findProduct(id);
        productRepository.delete(product);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> search(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return getAll();
        }

        return productRepository.search(keyword.trim())
                .stream()
                .map(productMapper::toResponse)
                .toList();
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    private void ensureSkuIsAvailable(String sku, Long currentProductId) {
        String normalizedSku = sku == null ? null : sku.trim();
        boolean exists = currentProductId == null
                ? productRepository.existsBySkuIgnoreCase(normalizedSku)
                : productRepository.existsBySkuIgnoreCaseAndIdNot(normalizedSku, currentProductId);

        if (exists) {
            throw new DuplicateSkuException(normalizedSku);
        }
    }
}
