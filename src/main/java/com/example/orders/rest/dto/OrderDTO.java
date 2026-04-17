package com.example.orders.rest.dto;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderDTO(
        Long id,
        Long customerId,
        Instant createdAt,
        OrderStatus status,
        BigDecimal totalAmount
) {
    public static OrderDTO from(Order o) {
        return new OrderDTO(o.id, o.customerId, o.createdAt, o.status, o.totalAmount);
    }
}
