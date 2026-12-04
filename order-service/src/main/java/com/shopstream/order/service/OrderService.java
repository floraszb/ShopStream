package com.shopstream.order.service;

import com.shopstream.order.client.ProductClient;
import com.shopstream.order.dto.OrderItemRequest;
import com.shopstream.order.dto.OrderResponse;
import com.shopstream.order.dto.ProductResponse;
import com.shopstream.order.model.CustomerOrder;
import com.shopstream.order.model.OrderItem;
import com.shopstream.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class OrderService {

    private final OrderRepository repository;
    private final ProductClient productClient;

    public OrderService(OrderRepository repository, ProductClient productClient) {
        this.repository = repository;
        this.productClient = productClient;
    }

    public OrderResponse createOrder(List<OrderItemRequest> requests) {
        BigDecimal total = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        for (OrderItemRequest request : requests) {
            ProductResponse product = productClient.getProduct(request.productId());

            BigDecimal lineTotal = product.price()
                .multiply(BigDecimal.valueOf(request.quantity()));

            total = total.add(lineTotal);
            orderItems.add(new OrderItem(
                product.id(),
                product.name(),
                product.price(),
                request.quantity(),
                lineTotal
            ));
        }

        CustomerOrder order = new CustomerOrder(total);
        orderItems.forEach(order::addItem);

        return OrderResponse.from(repository.save(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id) {
        CustomerOrder order = repository.findWithItemsById(id)
            .orElseThrow(() -> new OrderNotFoundException(id));
        return OrderResponse.from(order);
    }

    public static class OrderNotFoundException extends RuntimeException {
        public OrderNotFoundException(Long id) {
            super("Order not found with ID: " + id);
        }
    }
}
