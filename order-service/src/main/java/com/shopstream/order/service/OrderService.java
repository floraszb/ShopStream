package com.shopstream.order.service;

import com.shopstream.events.OrderItemEvent;
import com.shopstream.events.OrderPlacedEvent;
import com.shopstream.order.client.ProductClient;
import com.shopstream.order.dto.OrderItemRequest;
import com.shopstream.order.dto.OrderResponse;
import com.shopstream.order.dto.ProductResponse;
import com.shopstream.order.model.CustomerOrder;
import com.shopstream.order.model.OrderItem;
import com.shopstream.order.repository.OrderRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    @Value("${app.kafka.topics.order-events:order-events}")
    private String orderEventsTopic;

    private final OrderRepository repository;
    private final ProductClient productClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public OrderService(
            OrderRepository repository,
            ProductClient productClient,
            KafkaTemplate<String, Object> kafkaTemplate) {
        this.repository = repository;
        this.productClient = productClient;
        this.kafkaTemplate = kafkaTemplate;
    }

    public OrderResponse createOrder(List<OrderItemRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new IllegalArgumentException("An order must contain at least one item.");
        }

        BigDecimal total = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();
        List<OrderItemEvent> eventItems = new ArrayList<>();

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
            eventItems.add(new OrderItemEvent(product.id(), request.quantity()));
        }

        // The order is stored before publishing so the inventory consumer can
        // always find it when it processes OrderPlaced.
        CustomerOrder order = new CustomerOrder(total);
        orderItems.forEach(order::addItem);
        CustomerOrder savedOrder = repository.saveAndFlush(order);

        OrderPlacedEvent event = new OrderPlacedEvent(savedOrder.getId(), eventItems);
        String messageKey = String.valueOf(savedOrder.getId());

        // Publish only after the database commit. This prevents the product
        // service from processing an event before the order is visible to GET /orders.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                kafkaTemplate.send(orderEventsTopic, messageKey, event)
                        .whenComplete((metadata, error) -> {
                            if (error != null) {
                                log.error("Failed to publish OrderPlaced for order {}", messageKey, error);
                            } else {
                                log.info("Published OrderPlaced for order {}", messageKey);
                            }
                        });
            }
        });

        return OrderResponse.from(savedOrder);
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
