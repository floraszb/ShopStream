package com.shopstream.product.service;

import com.shopstream.product.dto.ProductRequest;
import com.shopstream.product.model.Product;
import com.shopstream.product.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional
public class ProductService {
    private final ProductRepository repository;
    private final ProductEventPublisher eventPublisher;

    public ProductService(ProductRepository repository, ProductEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    public Product create(ProductRequest request) {
        Product saved = repository.save(new Product(request.name(), request.description(),
            request.category(), request.price(), request.stock()));
        eventPublisher.publishCreated(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Product> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "products", key = "#id")
    public Product findById(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @CacheEvict(cacheNames = "products", key = "#id")
    public Product update(Long id, ProductRequest request) {
        Product product = findById(id);
        product.setName(request.name());
        product.setDescription(request.description());
        product.setCategory(request.category());
        product.setPrice(request.price());
        product.setStock(request.stock());
        Product saved = repository.save(product);
        eventPublisher.publishUpdated(saved);
        return saved;
    }

    @CacheEvict(cacheNames = "products", key = "#id")
    public void delete(Long id) {
        Product product = findById(id);
        repository.delete(product);
        eventPublisher.publishDeleted(id);
    }

    public static class ProductNotFoundException extends RuntimeException {
        public ProductNotFoundException(Long id) {
            super("Product not found with ID: " + id);
        }
    }
}
