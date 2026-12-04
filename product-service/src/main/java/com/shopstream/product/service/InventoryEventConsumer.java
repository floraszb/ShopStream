
package com.shopstream.product.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shopstream.events.InventoryEvent;
import com.shopstream.events.OrderItemEvent;
import com.shopstream.events.OrderPlacedEvent;
import com.shopstream.product.model.ProcessedOrder;
import com.shopstream.product.model.Product;
import com.shopstream.product.repository.ProcessedOrderRepository;
import com.shopstream.product.repository.ProductRepository;

@Service
public class InventoryEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventConsumer.class);

    private final ObjectMapper objectMapper;
    private final ProductRepository productRepository;
    private final ProcessedOrderRepository processedOrderRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ProductEventPublisher productEventPublisher;
    private final CacheManager cacheManager;
    private final String inventoryEventsTopic;

    public InventoryEventConsumer(
            ObjectMapper objectMapper,
            ProductRepository productRepository,
            ProcessedOrderRepository processedOrderRepository,
            KafkaTemplate<String, Object> kafkaTemplate,
            ProductEventPublisher productEventPublisher,
            CacheManager cacheManager,
            @Value("${app.kafka.topics.inventory-events:inventory-events}") String inventoryEventsTopic) {
        this.objectMapper = objectMapper;
        this.productRepository = productRepository;
        this.processedOrderRepository = processedOrderRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.productEventPublisher = productEventPublisher;
        this.cacheManager = cacheManager;
        this.inventoryEventsTopic = inventoryEventsTopic;
    }

        @KafkaListener(
            topics = "${app.kafka.topics.order-events:order-events}",
            groupId = "product-service"
    )
    @Transactional
    public void handleOrderEvent(Object event) {

        // Unwrap the Kafka record to get the actual event payload.
        if (event instanceof ConsumerRecord<?, ?> record) {
            event = record.value();
        }

        log.info("Kafka received event type: {}",
                event == null ? "null" : event.getClass().getName());

        OrderPlacedEvent orderPlacedEvent = null;

        if (event instanceof OrderPlacedEvent typedEvent) {
            orderPlacedEvent = typedEvent;
        } else if (event instanceof Map<?, ?> payload && payload.containsKey("items")) {
            orderPlacedEvent = objectMapper.convertValue(payload, OrderPlacedEvent.class);
        }

        if (orderPlacedEvent == null) {
            log.warn("Ignoring unsupported event: {}", event);
            return;
        }

        if (orderPlacedEvent.orderId() == null
                || orderPlacedEvent.items() == null
                || orderPlacedEvent.items().isEmpty()) {
            log.warn("Ignoring malformed OrderPlaced event: {}", event);
            return;
        }

        log.info("Received OrderPlaced event for order {}", orderPlacedEvent.orderId());

        reserveStock(orderPlacedEvent);
    }

    private void reserveStock(OrderPlacedEvent event) {

        Long orderId = event.orderId();

        // Idempotency: never reserve stock twice for the same order. If Kafka
        // redelivers the event, replay the saved result so the order can still finish.
        ProcessedOrder previousResult = processedOrderRepository.findById(orderId).orElse(null);
        if (previousResult != null) {
            publishInventoryResult(
                    orderId,
                    previousResult.getStatus(),
                    previousResult.getMessage()
            );
            return;
        }

        Map<Long, Integer> requestedQuantities = new TreeMap<>();

        for (OrderItemEvent item : event.items()) {
            requestedQuantities.merge(
                    item.productId(),
                    item.quantity(),
                    Integer::sum
            );
        }

        List<Product> productsToUpdate = new ArrayList<>();
        String rejectionReason = null;

        // Validate every item before changing any stock.
        for (Map.Entry<Long, Integer> entry : requestedQuantities.entrySet()) {
            Product product = productRepository.findByIdForUpdate(entry.getKey())
                    .orElse(null);

            if (product == null) {
                rejectionReason = "Product " + entry.getKey() + " does not exist";
                break;
            }

            if (product.getStock() < entry.getValue()) {
                rejectionReason = "Insufficient stock for product "
                        + entry.getKey();
                break;
            }

            productsToUpdate.add(product);
        }

        if (rejectionReason == null) {
            for (Product product : productsToUpdate) {
                int quantity = requestedQuantities.get(product.getId());
                product.setStock(product.getStock() - quantity);
            }

            productRepository.saveAll(productsToUpdate);

            // Stock is part of the searchable product document, so keep Elasticsearch in sync.
            productsToUpdate.forEach(product -> {
                productEventPublisher.publishUpdated(product);
                if (cacheManager.getCache("products") != null) {
                    cacheManager.getCache("products").evict(product.getId());
                }
            });

            String resultMessage = "Stock successfully reserved";
            processedOrderRepository.save(new ProcessedOrder(
                    orderId, "StockReserved", resultMessage));
            publishInventoryResult(orderId, "StockReserved", resultMessage);
        } else {
            processedOrderRepository.save(new ProcessedOrder(
                    orderId, "StockRejected", rejectionReason));
            publishInventoryResult(orderId, "StockRejected", rejectionReason);
        }
    }

    private void publishInventoryResult(
            Long orderId,
            String status,
            String message) {

        InventoryEvent result = new InventoryEvent(
                orderId,
                status,
                message
        );

        String messageKey = String.valueOf(orderId);

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                kafkaTemplate.send(inventoryEventsTopic, messageKey, result)
                        .whenComplete((metadata, error) -> {
                            if (error != null) {
                                log.error("Failed to publish inventory result for order {}", orderId, error);
                            } else {
                                log.info("Published {} for order {}", status, orderId);
                            }
                        });
            }
        });
    }
}
