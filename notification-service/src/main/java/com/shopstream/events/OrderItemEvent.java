package com.shopstream.events;

public record OrderItemEvent(
        Long productId,
        Integer quantity
) {
}
