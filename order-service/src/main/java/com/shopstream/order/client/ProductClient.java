package com.shopstream.order.client;

import com.shopstream.order.dto.ProductResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class ProductClient {

    private final RestClient restClient;

    public ProductClient(RestClient productRestClient) {
        this.restClient = productRestClient;
    }

    public ProductResponse getProduct(Long productId) {
        try {
            ProductResponse product = restClient.get()
                .uri("/products/{id}", productId)
                .retrieve()
                .body(ProductResponse.class);

            if (product == null) {
                throw new ProductServiceUnavailableException(
                    "Product service returned an empty response.");
            }
            return product;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw new ProductNotFoundException(productId);
            }
            throw new ProductServiceUnavailableException(
                "Product service returned HTTP " + ex.getStatusCode().value() + ".");
        } catch (RestClientException ex) {
            throw new ProductServiceUnavailableException(
                "Could not communicate with product service.");
        }
    }

    public static class ProductNotFoundException extends RuntimeException {
        public ProductNotFoundException(Long id) {
            super("Cannot create order: product " + id + " does not exist.");
        }
    }

    public static class ProductServiceUnavailableException extends RuntimeException {
        public ProductServiceUnavailableException(String message) {
            super(message);
        }
    }
}
