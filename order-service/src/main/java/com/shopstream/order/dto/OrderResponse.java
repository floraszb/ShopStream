package com.shopstream.order.dto;

import com.shopstream.order.model.CustomerOrder;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
    Long id,
    String status,
    LocalDateTime createdAt,
    BigDecimal totalAmount,
    List<OrderItemResponse> items
) {
    public static OrderResponse from(CustomerOrder order) {
        List<OrderItemResponse> items = order.getItems().stream()
            .map(item -> new OrderItemResponse(
                item.getProductId(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineTotal()
            )).toList();

        return new OrderResponse(
            order.getId(),
            order.getStatus().name(),
            order.getCreatedAt(),
            order.getTotalAmount(),
            items
        );
    }
}
