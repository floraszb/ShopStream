package com.shopstream.events;

import java.math.BigDecimal;

/** Snapshot event used to keep the search index synchronized with product data. */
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
