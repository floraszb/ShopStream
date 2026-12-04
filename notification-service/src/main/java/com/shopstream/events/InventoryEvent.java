package com.shopstream.events;

public record InventoryEvent(
        Long orderId,
        String status,
        String message
) {
}
