package com.shopstream.order.client;

import com.shopstream.order.dto.ProductResponse;
import feign.FeignException;
import org.springframework.stereotype.Component;

@Component
public class ProductClient {
    private final ProductApiFeignClient feignClient;

    public ProductClient(ProductApiFeignClient feignClient) {
        this.feignClient = feignClient;
    }

    public ProductResponse getProduct(Long productId) {
        try {
            ProductResponse product = feignClient.getProduct(productId);
            if (product == null) {
                throw new ProductServiceUnavailableException("Product service returned an empty response.");
            }
            return product;
        } catch (FeignException.NotFound ex) {
            throw new ProductNotFoundException(productId);
        } catch (FeignException ex) {
            throw new ProductServiceUnavailableException("Product service returned HTTP " + ex.status() + ".");
        }
    }

    public static class ProductNotFoundException extends RuntimeException {
        public ProductNotFoundException(Long id) { super("Cannot create order: product " + id + " does not exist."); }
    }
    public static class ProductServiceUnavailableException extends RuntimeException {
        public ProductServiceUnavailableException(String message) { super(message); }
    }
}
