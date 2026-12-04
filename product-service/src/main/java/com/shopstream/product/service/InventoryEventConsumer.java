package com.shopstream.product.service;

import com.shopstream.events.InventoryEvent;
import com.shopstream.events.OrderItemEvent;
import com.shopstream.events.OrderPlacedEvent;
import com.shopstream.product.model.Product;
import com.shopstream.product.model.ProcessedOrder;
import com.shopstream.product.repository.ProcessedOrderRepository;
import com.shopstream.product.repository.ProductRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class InventoryEventConsumer {

    private final ProductRepository productRepository;
    private final ProcessedOrderRepository processedOrderRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public InventoryEventConsumer(
            ProductRepository productRepository,
            ProcessedOrderRepository processedOrderRepository,
            KafkaTemplate<String, Object> kafkaTemplate) {
        this.productRepository = productRepository;
        this.processedOrderRepository = processedOrderRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(
            topics = "order-events",
            groupId = "product-service"
    )
    @Transactional
    public void handleOrderEvent(Object event) {
        // order-events also carries OrderConfirmed / OrderRejected. Inventory
        // reservation must run only for the initial OrderPlaced event.
        if (event instanceof OrderPlacedEvent orderPlacedEvent) {
            reserveStock(orderPlacedEvent);
        }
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
                kafkaTemplate.send("inventory-events", messageKey, result);
            }
        });
    }
}