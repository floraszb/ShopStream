package com.shopstream.events;

import java.util.List;

public record OrderPlacedEvent(
        Long orderId,
        List<OrderItemEvent> items
) {
}
