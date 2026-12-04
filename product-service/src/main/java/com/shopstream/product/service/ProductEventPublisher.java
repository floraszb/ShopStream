package com.shopstream.product.service;

import com.shopstream.events.ProductEvent;
import com.shopstream.product.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class ProductEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ProductEventPublisher.class);
    @Value("${app.kafka.topics.product-events:product-events}")
    private String productEventsTopic;

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public ProductEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishCreated(Product product) {
        publish(snapshot(product, "ProductCreated"));
    }

    public void publishUpdated(Product product) {
        publish(snapshot(product, "ProductUpdated"));
    }

    public void publishDeleted(Long productId) {
        publish(new ProductEvent(productId, "ProductDeleted", null, null, null, null, null));
    }

    private ProductEvent snapshot(Product product, String eventType) {
        return new ProductEvent(
                product.getId(), eventType, product.getName(), product.getDescription(),
                product.getCategory(), product.getPrice(), product.getStock());
    }

    private void publish(ProductEvent event) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Product events must be published inside a transaction.");
        }

        String key = String.valueOf(event.productId());
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                kafkaTemplate.send(productEventsTopic, key, event)
                        .whenComplete((result, error) -> {
                            if (error != null) {
                                log.error("Failed to publish {} for product {}", event.eventType(), key, error);
                            } else {
                                log.debug("Published {} for product {}", event.eventType(), key);
                            }
                        });
            }
        });
    }
}
