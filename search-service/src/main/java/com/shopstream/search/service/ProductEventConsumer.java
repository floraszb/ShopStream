package com.shopstream.search.service;

import com.shopstream.events.ProductEvent;
import com.shopstream.search.model.SearchProduct;
import com.shopstream.search.repository.SearchProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ProductEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ProductEventConsumer.class);
    private final SearchProductRepository repository;

    public ProductEventConsumer(SearchProductRepository repository) {
        this.repository = repository;
    }

    @KafkaListener(topics = "${app.kafka.topics.product-events:product-events}", groupId = "search-service")
    public void handleProductEvent(ProductEvent event) {
        if (event.productId() == null || event.eventType() == null) {
            log.warn("Ignoring malformed product event: {}", event);
            return;
        }

        switch (event.eventType()) {
            case "ProductCreated", "ProductUpdated" -> {
                if (event.name() == null || event.category() == null
                        || event.price() == null || event.stock() == null) {
                    log.warn("Ignoring incomplete {} event for product {}",
                            event.eventType(), event.productId());
                    return;
                }
                SearchProduct document = new SearchProduct(
                        String.valueOf(event.productId()), event.name(), event.description(),
                        event.category(), event.price().doubleValue(), event.stock());
                repository.save(document);
                log.info("Indexed product {} ({})", event.productId(), event.eventType());
            }
            case "ProductDeleted" -> {
                repository.deleteById(String.valueOf(event.productId()));
                log.info("Removed product {} from search index", event.productId());
            }
            default -> log.warn("Ignoring unknown product event type '{}'", event.eventType());
        }
    }
}
