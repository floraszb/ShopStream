package com.shopstream.events;

public record OrderStatusEvent(
        Long orderId,
        String status,
        String message
) {
}
