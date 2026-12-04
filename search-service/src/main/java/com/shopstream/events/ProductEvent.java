package com.shopstream.events;

import java.math.BigDecimal;

/** Must match the event contract published by product-service. */
public record ProductEvent(
        Long productId,
        String eventType,
        String name,
        String description,
        String category,
        BigDecimal price,
        Integer stock
) {
}
