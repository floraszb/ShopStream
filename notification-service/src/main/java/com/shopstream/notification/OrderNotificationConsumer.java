package com.shopstream.notification;

import com.shopstream.events.InventoryEvent;
import com.shopstream.events.OrderStatusEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderNotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderNotificationConsumer.class);

    @KafkaListener(
            topics = "${app.kafka.topics.order-events:order-events}",
            groupId = "notification-service"
    )
    public void handleOrderEvent(Object event) {
        // order-events contains both OrderPlaced and final status events.
        // Only final status events generate an email notification.
        if (event instanceof OrderStatusEvent statusEvent) {
            log.info("EMAIL to customer: order {} is {}. Details: {}",
                    statusEvent.orderId(), statusEvent.status(), statusEvent.message());
        }
    }

    @KafkaListener(
            topics = "${app.kafka.topics.inventory-events:inventory-events}",
            groupId = "notification-service"
    )
    public void handleInventoryEvent(InventoryEvent event) {
        // Consume inventory-events as required, but send the customer email
        // only after order-service has persisted and published the final status.
        log.info("Inventory update received for order {}: {}",
                event.orderId(), event.status());
    }
}
