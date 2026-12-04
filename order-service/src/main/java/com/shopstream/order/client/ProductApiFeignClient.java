package com.shopstream.order.client;

import com.shopstream.order.dto.ProductResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "product-service")
public interface ProductApiFeignClient {
    @GetMapping("/products/{id}")
    ProductResponse getProduct(@PathVariable("id") Long productId);
}
