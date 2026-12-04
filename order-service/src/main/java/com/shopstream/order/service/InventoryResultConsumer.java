package com.shopstream.order.service;

import com.shopstream.events.InventoryEvent;
import com.shopstream.events.OrderStatusEvent;
import com.shopstream.order.model.CustomerOrder;
import com.shopstream.order.model.OrderStatus;
import com.shopstream.order.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class InventoryResultConsumer {

    private static final Logger log = LoggerFactory.getLogger(InventoryResultConsumer.class);
    private static final String ORDER_EVENTS_TOPIC = "order-events";

    private final OrderRepository orderRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public InventoryResultConsumer(
            OrderRepository orderRepository,
            KafkaTemplate<String, Object> kafkaTemplate) {
        this.orderRepository = orderRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(
            topics = "inventory-events",
            groupId = "order-service"
    )
    @Transactional
    public void handleInventoryResult(InventoryEvent event) {
        CustomerOrder order = orderRepository.findById(event.orderId())
                .orElseThrow(() -> new IllegalStateException(
                        "Received inventory result for unknown order " + event.orderId()));

        // A duplicate inventory message must not produce a second final event/email.
        if (order.getStatus() == OrderStatus.CONFIRMED
                || order.getStatus() == OrderStatus.REJECTED) {
            log.info("Ignoring duplicate inventory result for completed order {}", order.getId());
            return;
        }

        OrderStatus newStatus;
        String finalEventName;

        if ("StockReserved".equals(event.status())) {
            newStatus = OrderStatus.CONFIRMED;
            finalEventName = "OrderConfirmed";
        } else if ("StockRejected".equals(event.status())) {
            newStatus = OrderStatus.REJECTED;
            finalEventName = "OrderRejected";
        } else {
            log.warn("Ignoring unknown inventory status '{}' for order {}",
                    event.status(), event.orderId());
            return;
        }

        order.setStatus(newStatus);
        orderRepository.save(order);

        OrderStatusEvent statusEvent = new OrderStatusEvent(
                order.getId(),
                finalEventName,
                event.message()
        );
        String messageKey = String.valueOf(order.getId());

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                kafkaTemplate.send(ORDER_EVENTS_TOPIC, messageKey, statusEvent);
            }
        });

        log.info("Order {} changed to {}: {}",
                order.getId(), order.getStatus(), event.message());
    }
}
